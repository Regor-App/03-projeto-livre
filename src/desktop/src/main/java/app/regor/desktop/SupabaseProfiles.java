package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

final class SupabaseProfiles {
    static final int MAX_BIO_LENGTH = 160;
    static final int MAX_NAME_LENGTH = 60;
    private static final String TABLE = "/rest/v1/profiles";
    private static final String FIELDS = "display_name,bio,discoverable";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseProfiles(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    CompletableFuture<Optional<Profile>> load() {
        return SupabaseAuth.sendAsync(request(ownProfilePath()).GET().build())
            .thenApply(SupabaseProfiles::readProfile);
    }

    CompletableFuture<List<DiscoveredProfile>> discover(String search) {
        String path = "/rest/v1/rpc/discover_profiles?search_name="
            + URLEncoder.encode(search, StandardCharsets.UTF_8);
        return SupabaseAuth.sendAsync(request(path).GET().build())
            .thenApply(SupabaseProfiles::readDiscovery);
    }

    CompletableFuture<Profile> save(Profile profile) {
        String displayName = profile.displayName();
        String bio = profile.bio();
        if (displayName.isBlank() || displayName.codePointCount(0, displayName.length()) > MAX_NAME_LENGTH) {
            return CompletableFuture.failedFuture(
                new IllegalArgumentException("Use um nome com até 60 caracteres."));
        }
        if (bio.codePointCount(0, bio.length()) > MAX_BIO_LENGTH) {
            return CompletableFuture.failedFuture(
                new IllegalArgumentException("Use uma bio com até 160 caracteres."));
        }
        return update(profile).thenCompose(updated -> {
            if (updated.isPresent()) {
                return CompletableFuture.completedFuture(updated.get());
            }
            return create(profile).thenCompose(created -> {
                if (created.isPresent()) {
                    return CompletableFuture.completedFuture(created.get());
                }
                // Outra janela pode ter criado o perfil depois da primeira tentativa.
                return update(profile).thenApply(saved -> saved.orElseThrow(
                    () -> new IllegalStateException("O Supabase não confirmou a alteração.")));
            });
        });
    }

    private CompletableFuture<Optional<Profile>> update(Profile profile) {
        return write(ownProfilePath(), "PATCH", "return=representation",
            Map.of("display_name", profile.displayName(), "bio", profile.bio(),
                "discoverable", profile.discoverable()));
    }

    private CompletableFuture<Optional<Profile>> create(Profile profile) {
        return write(TABLE + "?on_conflict=id&select=" + FIELDS, "POST",
            "resolution=ignore-duplicates,return=representation",
            Map.of("id", session.userId().toString(), "display_name", profile.displayName(),
                "bio", profile.bio(), "discoverable", profile.discoverable()));
    }

    private CompletableFuture<Optional<Profile>> write(
            String path, String method, String preference, Map<String, ?> values) {
        try {
            var request = request(path)
                .header("Content-Type", "application/json")
                .header("Prefer", preference)
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(values)))
                .build();
            return SupabaseAuth.sendAsync(request).thenApply(SupabaseProfiles::readProfile);
        } catch (JsonProcessingException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    private String ownProfilePath() {
        return TABLE + "?id=eq." + session.userId() + "&select=" + FIELDS;
    }

    private HttpRequest.Builder request(String path) {
        return auth.request(path).header("Authorization", "Bearer " + session.accessToken());
    }

    private static void checkResponse(HttpResponse<String> response, String message) {
        if (response.statusCode() == 401) {
            throw new IllegalStateException("Sua sessão expirou. Saia da conta e entre novamente.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(message);
        }
    }

    private static Optional<Profile> readProfile(HttpResponse<String> response) {
        checkResponse(response, "O Supabase não conseguiu acessar seu perfil.");
        try {
            var rows = JSON.readTree(response.body());
            if (rows != null && rows.isArray()) {
                if (rows.isEmpty()) {
                    return Optional.empty();
                }
                var name = rows.get(0).path("display_name");
                var bio = rows.get(0).path("bio");
                var discoverable = rows.get(0).path("discoverable");
                if (rows.size() == 1 && name.isTextual() && !name.asText().isBlank()
                        && bio.isTextual() && discoverable.isBoolean()) {
                    return Optional.of(new Profile(name.asText(), bio.asText(), discoverable.asBoolean()));
                }
            }
        } catch (JsonProcessingException ignored) {
            // A API pode retornar uma resposta inválida.
        }
        throw new IllegalStateException("A resposta do perfil veio incompleta.");
    }

    private static List<DiscoveredProfile> readDiscovery(HttpResponse<String> response) {
        String message = "Não foi possível carregar os perfis. Tente novamente.";
        checkResponse(response, message);
        try {
            var rows = JSON.readTree(response.body());
            if (rows == null || !rows.isArray()) {
                throw new IllegalStateException(message);
            }
            var results = new ArrayList<DiscoveredProfile>();
            for (var row : rows) {
                var name = row.path("display_name");
                var bio = row.path("bio");
                if (!name.isTextual() || !bio.isTextual()) {
                    throw new IllegalStateException(message);
                }
                results.add(new DiscoveredProfile(name.asText(), bio.asText()));
            }
            return results;
        } catch (JsonProcessingException error) {
            throw new IllegalStateException(message, error);
        }
    }

    record Profile(String displayName, String bio, boolean discoverable) {}

    record DiscoveredProfile(String displayName, String bio) {}
}
