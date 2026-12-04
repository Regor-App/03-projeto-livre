package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

final class SupabaseProfiles {
    private static final String TABLE = "/rest/v1/profiles";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseProfiles(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    CompletableFuture<Optional<String>> load() {
        return SupabaseAuth.sendAsync(request(ownProfilePath()).GET().build())
            .thenApply(SupabaseProfiles::readDisplayName);
    }

    CompletableFuture<String> save(String displayName) {
        if (displayName.isBlank() || displayName.codePointCount(0, displayName.length()) > 60) {
            return CompletableFuture.failedFuture(
                new IllegalArgumentException("Use um nome com até 60 caracteres."));
        }
        return update(displayName).thenCompose(updated -> {
            if (updated.isPresent()) {
                return CompletableFuture.completedFuture(updated.get());
            }
            return create(displayName).thenCompose(created -> {
                if (created.isPresent()) {
                    return CompletableFuture.completedFuture(created.get());
                }
                // Outra janela pode ter criado o perfil depois da primeira tentativa.
                return update(displayName).thenApply(saved -> saved.orElseThrow(
                    () -> new IllegalStateException("O Supabase não confirmou a alteração.")));
            });
        });
    }

    private CompletableFuture<Optional<String>> update(String displayName) {
        return write(ownProfilePath(), "PATCH", "return=representation",
            Map.of("display_name", displayName));
    }

    private CompletableFuture<Optional<String>> create(String displayName) {
        return write(TABLE + "?on_conflict=id&select=display_name", "POST",
            "resolution=ignore-duplicates,return=representation",
            Map.of("id", session.userId().toString(), "display_name", displayName));
    }

    private CompletableFuture<Optional<String>> write(
            String path, String method, String preference, Map<String, String> values) {
        try {
            var request = request(path)
                .header("Content-Type", "application/json")
                .header("Prefer", preference)
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(values)))
                .build();
            return SupabaseAuth.sendAsync(request).thenApply(SupabaseProfiles::readDisplayName);
        } catch (JsonProcessingException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    private String ownProfilePath() {
        return TABLE + "?id=eq." + session.userId() + "&select=display_name";
    }

    private HttpRequest.Builder request(String path) {
        return auth.request(path).header("Authorization", "Bearer " + session.accessToken());
    }

    private static Optional<String> readDisplayName(HttpResponse<String> response) {
        if (response.statusCode() == 401) {
            throw new IllegalStateException("Sua sessão expirou. Saia da conta e entre novamente.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("O Supabase não conseguiu acessar seu perfil.");
        }
        try {
            var rows = JSON.readTree(response.body());
            if (rows != null && rows.isArray()) {
                if (rows.isEmpty()) {
                    return Optional.empty();
                }
                var name = rows.get(0).path("display_name");
                if (rows.size() == 1 && name.isTextual() && !name.asText().isBlank()) {
                    return Optional.of(name.asText());
                }
            }
        } catch (JsonProcessingException ignored) {
            // A API pode retornar uma resposta inválida.
        }
        throw new IllegalStateException("A resposta do perfil veio incompleta.");
    }
}
