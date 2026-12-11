package app.regor.desktop;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseCommunities {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;
    record Community(String slug, String title, String description, boolean joined) {}
    record Notice(UUID id, String title, String body, OffsetDateTime publishedAt) {}
    record Submission(UUID id, String kind, String title, String status, OffsetDateTime createdAt) {}

    SupabaseCommunities(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    CompletableFuture<List<Community>> list() {
        return call("study_community_list", null).thenApply(SupabaseCommunities::parseCommunities);
    }
    CompletableFuture<List<Notice>> feed(String slug) {
        return call("study_community_feed", Map.of("target_slug", slug)).thenApply(SupabaseCommunities::parseNotices);
    }
    CompletableFuture<Void> membership(String slug, boolean join) {
        return call("study_community_membership", Map.of("target_slug", slug, "join_group", join)).thenAccept(body -> {
            if (!"true".equals(body.strip())) throw new IllegalStateException("Comunidade indisponível.");
        });
    }

    CompletableFuture<Void> submit(String kind, String slug, String title, String body) {
        var args = new java.util.HashMap<String, Object>();
        args.put("submission_kind", kind);
        args.put("target_slug", slug);
        args.put("submission_title", title);
        args.put("submission_body", body);
        return call("study_submit_content", args).thenAccept(response -> {
            if (!"true".equals(response.strip())) throw new IllegalStateException("Não foi possível enviar.");
        });
    }

    CompletableFuture<List<Submission>> submissions() {
        return call("study_my_submissions", null).thenApply(SupabaseCommunities::parseSubmissions);
    }

    static List<Submission> parseSubmissions(String body) {
        try {
            var rows = JSON.readTree(body);
            if (rows == null || !rows.isArray()) throw new IllegalArgumentException();
            var result = new ArrayList<Submission>();
            for (var row : rows) {
                String kind = row.path("kind").asText();
                String status = row.path("status").asText();
                if (!row.path("id").isTextual() || !row.path("title").isTextual()
                    || !row.path("created_at").isTextual()
                    || !List.of("community", "notice").contains(kind)
                    || !List.of("pending", "approved", "rejected").contains(status)) throw new IllegalArgumentException();
                result.add(new Submission(UUID.fromString(row.path("id").asText()), kind,
                    row.path("title").asText(), status, OffsetDateTime.parse(row.path("created_at").asText())));
            }
            return List.copyOf(result);
        } catch (Exception ex) {
            throw new IllegalStateException("Solicitações inválidas.", ex);
        }
    }

    private CompletableFuture<String> call(String rpc, Map<String, ?> args) {
        try {
            var request = auth.request("/rest/v1/rpc/" + rpc).header("Authorization", "Bearer " + session.accessToken());
            if (args == null) request.GET();
            else request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(args)));
            return SupabaseAuth.sendAsync(request.build()).thenApply(response -> {
                if (response.statusCode() == 401) throw new IllegalStateException("Sua sessão expirou. Entre novamente.");
                if (response.statusCode() < 200 || response.statusCode() >= 300)
                    throw new IllegalStateException("Não foi possível acessar as comunidades.");
                return response.body();
            });
        } catch (Exception ex) {
            return CompletableFuture.failedFuture(ex);
        }
    }

    static List<Community> parseCommunities(String body) {
        try {
            var rows = JSON.readTree(body);
            if (rows == null || !rows.isArray()) throw new IllegalArgumentException();
            var result = new ArrayList<Community>();
            for (var row : rows) {
                if (!row.path("slug").isTextual() || !row.path("slug").asText().matches("[a-z0-9-]{1,40}")
                    || !row.path("title").isTextual() || row.path("title").asText().isBlank()
                    || !row.path("description").isTextual() || !row.path("joined").isBoolean()) throw new IllegalArgumentException();
                result.add(new Community(row.path("slug").asText(), row.path("title").asText(),
                    row.path("description").asText(), row.path("joined").asBoolean()));
            }
            return List.copyOf(result);
        } catch (Exception ex) {
            throw new IllegalStateException("Catálogo inválido.", ex);
        }
    }

    static List<Notice> parseNotices(String body) {
        try {
            var rows = JSON.readTree(body);
            if (rows == null || !rows.isArray()) throw new IllegalArgumentException();
            var result = new ArrayList<Notice>();
            for (var row : rows) {
                if (!row.path("id").isTextual() || !row.path("title").isTextual()
                    || !row.path("body").isTextual() || !row.path("published_at").isTextual()) throw new IllegalArgumentException();
                result.add(new Notice(UUID.fromString(row.path("id").asText()), row.path("title").asText(),
                    row.path("body").asText(), OffsetDateTime.parse(row.path("published_at").asText())));
            }
            return List.copyOf(result);
        } catch (Exception ex) {
            throw new IllegalStateException("Avisos inválidos.", ex);
        }
    }
}
