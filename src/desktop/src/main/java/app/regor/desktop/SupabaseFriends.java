package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseFriends {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String RPC = "/rest/v1/rpc/";
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseFriends(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    CompletableFuture<List<Person>> search(String name) {
        return get("friend_search?search_name=" + URLEncoder.encode(name, StandardCharsets.UTF_8));
    }

    CompletableFuture<List<Person>> connections() {
        return get("friend_connections");
    }

    CompletableFuture<List<Person>> blocked() {
        return get("friend_blocked");
    }

    CompletableFuture<Void> block(UUID target, boolean block) {
        return mutation("friend_block", Map.of("target_id", target.toString(),
            "action_name", block ? "block" : "unblock"), "Não foi possível alterar o bloqueio. Atualize a lista.");
    }

    CompletableFuture<Void> report(UUID target, Reason reason) {
        return mutation("friend_report", Map.of("target_id", target.toString(),
            "reason_name", reason.name().toLowerCase(Locale.ROOT)),
            "Denúncia indisponível. Pode já existir uma denúncia pendente ou o limite diário ter sido atingido.");
    }

    private CompletableFuture<Void> mutation(String path, Map<String, String> values, String failure) {
        try {
            var body = JSON.writeValueAsString(values);
            return SupabaseAuth.sendAsync(request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build()).thenAccept(response -> {
                    check(response);
                    if (!"true".equals(response.body().strip())) throw new IllegalStateException(failure);
                });
        } catch (JsonProcessingException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    private CompletableFuture<List<Person>> get(String path) {
        return SupabaseAuth.sendAsync(request(path).GET().build()).thenApply(response -> {
            check(response);
            return parsePeople(response.body());
        });
    }

    CompletableFuture<Void> act(UUID target, Action action) {
        try {
            var body = JSON.writeValueAsString(Map.of(
                "target_id", target.toString(), "action_name", action.name().toLowerCase(Locale.ROOT)));
            return SupabaseAuth.sendAsync(request("friend_action")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build()).thenAccept(response -> {
                    check(response);
                    if (!"true".equals(response.body().strip())) {
                        throw new IllegalStateException(action == Action.REQUEST
                            ? "Solicitação indisponível. Confira a visibilidade do seu perfil e o limite de solicitações."
                            : "A solicitação mudou. Atualize a lista e tente novamente.");
                    }
                });
        } catch (JsonProcessingException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    private HttpRequest.Builder request(String path) {
        return auth.request(RPC + path).header("Authorization", "Bearer " + session.accessToken());
    }

    private static void check(HttpResponse<String> response) {
        if (response.statusCode() == 401) {
            throw new IllegalStateException("Sua sessão expirou. Saia da conta e entre novamente.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Não foi possível acessar as amizades. Tente novamente.");
        }
    }

    static List<Person> parsePeople(String body) {
        try {
            var rows = JSON.readTree(body);
            if (rows == null || !rows.isArray()) throw new IllegalArgumentException();
            var people = new ArrayList<Person>();
            for (var row : rows) {
                if (!row.path("id").isTextual() || !row.path("display_name").isTextual()
                        || row.path("display_name").asText().isBlank()
                        || !row.path("bio").isTextual() || !row.path("relationship").isTextual()) {
                    throw new IllegalArgumentException();
                }
                people.add(new Person(UUID.fromString(row.path("id").asText()),
                    row.path("display_name").asText(), row.path("bio").asText(),
                    State.valueOf(row.path("relationship").asText().toUpperCase(Locale.ROOT))));
            }
            return List.copyOf(people);
        } catch (JsonProcessingException | IllegalArgumentException error) {
            throw new IllegalStateException("A resposta das amizades veio incompleta.", error);
        }
    }

    enum Action { REQUEST, ACCEPT, DECLINE, CANCEL, REMOVE }
    enum State {
        NONE, INCOMING, OUTGOING, FRIEND, UNAVAILABLE, BLOCKED;

        List<Action> actions() {
            return switch (this) {
                case NONE -> List.of(Action.REQUEST);
                case INCOMING -> List.of(Action.ACCEPT, Action.DECLINE);
                case OUTGOING -> List.of(Action.CANCEL);
                case FRIEND -> List.of(Action.REMOVE);
                case UNAVAILABLE, BLOCKED -> List.of();
            };
        }
    }

    enum Reason {
        HARASSMENT("Assédio ou intimidação"),
        SPAM("Spam ou fraude"),
        IMPERSONATION("Falsidade de identidade"),
        INAPPROPRIATE("Conteúdo inadequado"),
        OTHER("Outro");
        private final String label;
        Reason(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    record Person(UUID id, String displayName, String bio, State state) {}
}
