package app.regor.desktop;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseMessages {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseMessages(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    record Contact(UUID id, String name, long unread) {
        @Override public String toString() { return name + (unread > 0 ? " · " + unread : ""); }
    }
    record Message(UUID id, String body, boolean mine, OffsetDateTime time, boolean read) {}

    CompletableFuture<List<Contact>> contacts() {
        return call("chat_contacts", null).thenApply(SupabaseMessages::parseContacts);
    }
    CompletableFuture<List<Message>> thread(UUID target) {
        return call("chat_thread", Map.of("target_id", target.toString())).thenApply(SupabaseMessages::parseThread);
    }
    CompletableFuture<Void> send(UUID target, String body) {
        return mutate("chat_send", Map.of("target_id", target.toString(), "message_body", body));
    }
    CompletableFuture<Void> read(UUID target, UUID through) {
        return mutate("chat_read", Map.of("target_id", target.toString(), "through_id", through.toString()));
    }
    private CompletableFuture<Void> mutate(String rpc, Map<String,String> args) {
        return call(rpc,args).thenAccept(body -> {
            if (!body.strip().equals("true")) throw new IllegalStateException("A conversa está indisponível ou a mensagem não atende às regras.");
        });
    }
    private CompletableFuture<String> call(String rpc, Map<String,String> args) {
        try {
            var request = auth.request("/rest/v1/rpc/"+rpc).header("Authorization","Bearer "+session.accessToken());
            if (args == null) request.GET();
            else request.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(args)));
            return SupabaseAuth.sendAsync(request.build()).thenApply(response -> {
                if (response.statusCode()==401) throw new IllegalStateException("Sua sessão expirou. Entre novamente.");
                if (response.statusCode()<200 || response.statusCode()>=300) throw new IllegalStateException("Não foi possível acessar as mensagens.");
                return response.body();
            });
        } catch (Exception error) { return CompletableFuture.failedFuture(error); }
    }
    static List<Contact> parseContacts(String body) {
        try {
            var rows=JSON.readTree(body);
            if(rows==null || !rows.isArray()) throw new IllegalArgumentException();
            var result=new ArrayList<Contact>();
            for(var row:rows) {
                if(!row.path("id").isTextual() || !row.path("display_name").isTextual() || row.path("display_name").asText().isBlank()
                    || !row.path("unread").isIntegralNumber() || !row.path("unread").canConvertToLong() || row.path("unread").asLong()<0) throw new IllegalArgumentException();
                result.add(new Contact(UUID.fromString(row.path("id").asText()),row.path("display_name").asText(),row.path("unread").asLong()));
            }
            return List.copyOf(result);
        } catch(Exception error) { throw new IllegalStateException("Lista de contatos inválida.",error); }
    }
    static List<Message> parseThread(String body) {
        try {
            var rows=JSON.readTree(body);
            if(rows==null || !rows.isArray()) throw new IllegalArgumentException();
            var result=new ArrayList<Message>();
            for(var row:rows) {
                if(!row.path("id").isTextual() || !row.path("body").isTextual() || !row.path("mine").isBoolean()
                   || !row.path("is_read").isBoolean() || !row.path("created_at").isTextual()) throw new IllegalArgumentException();
                result.add(new Message(UUID.fromString(row.path("id").asText()),row.path("body").asText(),row.path("mine").asBoolean(),
                    OffsetDateTime.parse(row.path("created_at").asText()),row.path("is_read").asBoolean()));
            }
            return List.copyOf(result);
        } catch(Exception error) { throw new IllegalStateException("Histórico de mensagens inválido.",error); }
    }
}
