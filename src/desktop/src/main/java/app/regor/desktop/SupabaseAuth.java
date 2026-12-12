package app.regor.desktop;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseAuth {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    private final URI project;
    private final String publishableKey;

    SupabaseAuth(URI project, String publishableKey) {
        this.project = project;
        this.publishableKey = publishableKey;
    }

    static SupabaseAuth fromSession(Session session) {
        if (session != null && !session.supabaseUrl().isBlank() && !session.supabasePublishableKey().isBlank()) {
            URI project = URI.create(session.supabaseUrl().strip());
            return new SupabaseAuth(project, session.supabasePublishableKey().strip());
        }
        return fromEnvironment();
    }

    static SupabaseAuth fromEnvironment() {
        var defaults = new Properties();
        try (var input = SupabaseAuth.class.getResourceAsStream("/regor-connection.properties")) {
            if (input != null) defaults.load(input);
        } catch (IOException error) {
            throw new IllegalStateException("Não foi possível ler a configuração pública.", error);
        }
        String url = System.getenv("SUPABASE_URL");
        String key = System.getenv("SUPABASE_PUBLISHABLE_KEY");
        if (url == null || url.isBlank()) url = defaults.getProperty("SUPABASE_URL");
        if (key == null || key.isBlank()) key = defaults.getProperty("SUPABASE_PUBLISHABLE_KEY");
        if (url == null || url.isBlank() || key == null || !key.startsWith("sb_publishable_")) {
            throw new IllegalStateException("Configure a URL e a chave Publishable do Supabase.");
        }
        URI project = URI.create(url.strip());
        if (!"https".equalsIgnoreCase(project.getScheme()) || project.getHost() == null) {
            throw new IllegalStateException("A URL do Supabase deve usar HTTPS.");
        }
        return new SupabaseAuth(project, key);
    }

    URI project() {
        return project;
    }

    HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(project.resolve(path))
                .timeout(Duration.ofSeconds(15))
                .header("apikey", publishableKey);
    }

    static CompletableFuture<HttpResponse<String>> sendAsync(HttpRequest request) {
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString());
    }

    static final class SessionExpiredException extends IllegalStateException {
        SessionExpiredException() { super("Sua sessão expirou. Entre novamente."); }
    }

    static final class Session {
        private final UUID userId;
        private final String email;
        private final String supabaseUrl;
        private final String supabasePublishableKey;
        private volatile Credentials credentials;

        Session(UUID userId, String email, String accessToken, String refreshToken, Instant expiresAt) {
            this(userId, email, accessToken, refreshToken, expiresAt, "", "");
        }

        Session(UUID userId, String email, String accessToken, String refreshToken, Instant expiresAt,
                String supabaseUrl, String supabasePublishableKey) {
            this.userId = userId;
            this.email = email;
            this.supabaseUrl = supabaseUrl == null ? "" : supabaseUrl;
            this.supabasePublishableKey = supabasePublishableKey == null ? "" : supabasePublishableKey;
            this.credentials = new Credentials(accessToken, refreshToken, expiresAt);
        }

        UUID userId() { return userId; }
        String email() { return email; }
        String accessToken() { return credentials.accessToken(); }
        String refreshToken() { return credentials.refreshToken(); }
        String supabaseUrl() { return supabaseUrl; }
        String supabasePublishableKey() { return supabasePublishableKey; }

        boolean needsRefresh(Instant now) {
            return !credentials.refreshToken().isBlank()
                    && !credentials.expiresAt().isAfter(now.plusSeconds(120));
        }

        void replaceWith(Session renewed) {
            if (!userId.equals(renewed.userId()) || renewed.refreshToken().isBlank())
                throw new SessionExpiredException();
            credentials = renewed.credentials;
        }

        @Override public String toString() { return "Sessão Regor"; }

        private record Credentials(String accessToken, String refreshToken, Instant expiresAt) {
            @Override public String toString() { return "Credenciais Regor"; }
        }
    }
}