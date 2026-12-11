package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseDiscovery {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseDiscovery(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    CompletableFuture<List<SupabaseFriends.Person>> deck(String name) {
        return get("discovery_deck?search_name=" + URLEncoder.encode(name, StandardCharsets.UTF_8))
            .thenApply(SupabaseFriends::parsePeople);
    }

    CompletableFuture<Void> skip(UUID target) {
        return post("discovery_skip", Map.of("target_id", target.toString()));
    }

    CompletableFuture<Void> reset() { return post("discovery_reset", Map.of()); }

    CompletableFuture<List<Photo>> ownPhotos() { return photos(session.userId()); }

    CompletableFuture<List<Photo>> photos(UUID target) {
        return get("discovery_photo_list?target_id=" + target).thenApply(SupabaseDiscovery::parsePhotos);
    }

    CompletableFuture<Void> savePhoto(int slot, String jpeg) {
        Map<String, Object> values = new HashMap<>();
        values.put("photo_slot", slot);
        values.put("photo_data", jpeg);
        return post("discovery_photo_save", values);
    }

    private CompletableFuture<String> get(String path) {
        return SupabaseAuth.sendAsync(request(path).GET().build()).thenApply(SupabaseDiscovery::check);
    }

    private CompletableFuture<Void> post(String path, Map<String, ?> values) {
        try {
            return SupabaseAuth.sendAsync(request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(values))).build())
                .thenAccept(response -> {
                    if (!"true".equals(check(response).strip()))
                        throw new IllegalStateException("Não foi possível concluir a ação. Atualize a página.");
                });
        } catch (JsonProcessingException error) { return CompletableFuture.failedFuture(error); }
    }

    private HttpRequest.Builder request(String path) {
        return auth.request("/rest/v1/rpc/" + path).header("Authorization", "Bearer " + session.accessToken());
    }

    private static String check(HttpResponse<String> response) {
        if (response.statusCode() == 401) throw new IllegalStateException("Sua sessão expirou. Entre novamente.");
        if (response.statusCode() < 200 || response.statusCode() >= 300)
            throw new IllegalStateException("Não foi possível acessar a descoberta. Confira a conexão.");
        return response.body();
    }

    static List<Photo> parsePhotos(String body) {
        try {
            var rows = JSON.readTree(body);
            if (rows == null || !rows.isArray() || rows.size() > 5) throw new IllegalArgumentException();
            var result = new ArrayList<Photo>();
            int previous = 0;
            for (var row : rows) {
                var slot = row.path("slot");
                var data = row.path("jpeg_base64");
                if (!slot.isIntegralNumber() || slot.asInt() <= previous || slot.asInt() > 5
                        || !data.isTextual() || data.asText().length() > 280000) throw new IllegalArgumentException();
                previous = slot.asInt();
                result.add(new Photo(previous, data.asText()));
            }
            return List.copyOf(result);
        } catch (JsonProcessingException | IllegalArgumentException error) {
            throw new IllegalStateException("Resposta de fotos inválida.", error);
        }
    }

    record Photo(int slot, String jpeg) {
        @Override public String toString() { return "Foto de perfil " + slot; }
    }
}
