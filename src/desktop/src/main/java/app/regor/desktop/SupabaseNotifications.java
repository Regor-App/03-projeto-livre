package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseNotifications {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseNotifications(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    CompletableFuture<List<Notice>> list() {
        return get("notification_list").thenApply(SupabaseNotifications::parse);
    }

    CompletableFuture<Long> unread() {
        return get("notification_count").thenApply(SupabaseNotifications::parseCount);
    }

    CompletableFuture<Void> markRead(UUID id) {
        String body = id == null ? "{}" : "{\"notification_id\":\"" + id + "\"}";
        return SupabaseAuth.sendAsync(request("notification_read")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()).thenAccept(response -> {
                if (!"true".equals(check(response).strip())) {
                    throw new IllegalStateException("O aviso mudou. Atualize a lista.");
                }
            });
    }

    private CompletableFuture<String> get(String path) {
        return SupabaseAuth.sendAsync(request(path).GET().build()).thenApply(SupabaseNotifications::check);
    }

    private HttpRequest.Builder request(String path) {
        return auth.request("/rest/v1/rpc/" + path).header("Authorization", "Bearer " + session.accessToken());
    }

    private static String check(HttpResponse<String> response) {
        if (response.statusCode() == 401) throw new IllegalStateException("Sua sessão expirou. Entre novamente.");
        if (response.statusCode() < 200 || response.statusCode() >= 300)
            throw new IllegalStateException("Não foi possível acessar as notificações.");
        return response.body();
    }

    static long parseCount(String body) {
        try {
            var value = JSON.readTree(body);
            if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.asLong() < 0)
                throw new IllegalArgumentException();
            return value.asLong();
        } catch (JsonProcessingException | IllegalArgumentException error) {
            throw new IllegalStateException("Contagem de notificações inválida.", error);
        }
    }

    static List<Notice> parse(String body) {
        try {
            var rows = JSON.readTree(body);
            if (rows == null || !rows.isArray()) throw new IllegalArgumentException();
            var notices = new ArrayList<Notice>();
            for (var row : rows) {
                if (!row.path("id").isTextual() || !row.path("sender_name").isTextual()
                    || row.path("sender_name").asText().isBlank() || !row.path("kind").isTextual()
                    || !row.path("created_at").isTextual() || !row.path("is_read").isBoolean())
                    throw new IllegalArgumentException();
                Kind kind = switch (row.path("kind").asText()) {
                    case "friend_request" -> Kind.REQUEST;
                    case "friend_accepted" -> Kind.ACCEPTED;
                    default -> throw new IllegalArgumentException();
                };
                notices.add(new Notice(UUID.fromString(row.path("id").asText()),
                    row.path("sender_name").asText(), kind, OffsetDateTime.parse(row.path("created_at").asText()),
                    row.path("is_read").asBoolean()));
            }
            return List.copyOf(notices);
        } catch (JsonProcessingException | IllegalArgumentException | java.time.DateTimeException error) {
            throw new IllegalStateException("A resposta das notificações veio incompleta.", error);
        }
    }

    enum Kind { REQUEST, ACCEPTED }
    record Notice(UUID id, String sender, Kind kind, OffsetDateTime createdAt, boolean read) {
        String description() {
            return sender + (kind == Kind.REQUEST ? " enviou uma solicitação de amizade." : " aceitou sua solicitação de amizade.");
        }
    }
}
