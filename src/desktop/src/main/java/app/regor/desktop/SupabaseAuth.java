package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class SupabaseAuth {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10)).build();

    private final URI project;
    private final String publishableKey;

    SupabaseAuth(URI project, String publishableKey) {
        this.project = project;
        this.publishableKey = publishableKey;
    }

    static SupabaseAuth fromEnvironment() {
        var defaults = new java.util.Properties();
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

    static CompletableFuture<Session> signInWithPassword(String email, String password) {
        return CompletableFuture.supplyAsync(() -> fromEnvironment().authenticatePassword(email, password));
    }

    Session authenticatePassword(String email, String password) {
        return exchange("password", Map.of("email", email, "password", password));
    }

    Session refresh(String token) {
        return exchange("refresh_token", Map.of("refresh_token", token));
    }

    void revoke(Session session) {
        try {
            HTTP.send(request("/auth/v1/logout?scope=local")
                .header("Authorization", "Bearer " + session.accessToken())
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());
        } catch (IOException ignored) {
            // The local credential is already cleared; a network failure must not restore it.
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    Session exchangeCode(String code, String verifier) {
        return exchange("pkce", Map.of("auth_code", code, "code_verifier", verifier));
    }

    void requestRecovery(String email, String redirect, String challenge) {
        sendAccountChange("/auth/v1/recover?redirect_to=" + URLEncoder.encode(redirect, StandardCharsets.UTF_8),
            "POST", Map.of("email", email, "code_challenge", challenge, "code_challenge_method", "s256"), null);
    }

    static CompletableFuture<Void> sendEmailCode(String email, boolean recovery) {
        return CompletableFuture.runAsync(() -> {
            var auth = fromEnvironment();
            auth.sendAccountChange(recovery ? "/auth/v1/recover" : "/auth/v1/resend",
                "POST", recovery ? Map.of("email", email) : Map.of("email", email, "type", "signup"), null);
        });
    }

    static CompletableFuture<Session> verifyEmailCode(String email, String code, boolean recovery) {
        if (!AuthValidation.isEmail(email) || !AuthValidation.isEmailCode(code)) {
            return CompletableFuture.failedFuture(new IllegalStateException("Informe um e-mail e um código válidos."));
        }
        return CompletableFuture.supplyAsync(() -> {
            var auth = fromEnvironment();
            Session session = auth.exchangeAt("/auth/v1/verify",
                Map.of("email", email, "token", code, "type", recovery ? "recovery" : "email"));
            if (!email.equalsIgnoreCase(session.email()))
                throw new IllegalStateException("O código pertence a outra conta.");
            return session;
        });
    }

    static CompletableFuture<Void> updatePassword(Session session, String password) {
        return CompletableFuture.runAsync(() -> fromEnvironment().sendAccountChange(
            "/auth/v1/user", "PUT", Map.of("password", password), session));
    }

    private void sendAccountChange(String path, String method, Map<String, String> payload, Session session) {
        try {
            var request = request(path).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload)));
            if (session != null) {
                request.header("Authorization", "Bearer " + session.accessToken());
            }
            var response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                if (response.statusCode() == 429) {
                    throw new IllegalStateException("Aguarde alguns minutos antes de tentar novamente.");
                }
                throw new IllegalStateException(session == null
                    ? "Não foi possível solicitar o e-mail. Confira o endereço e tente novamente."
                    : "Não foi possível salvar a senha. Escolha outra ou solicite um novo código.");
            }
        } catch (IOException error) {
            throw new IllegalStateException("Não foi possível conectar ao Supabase.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("A recuperação foi interrompida.");
        }
    }

    private Session exchange(String grantType, Map<String, String> payload) {
        return exchangeAt("/auth/v1/token?grant_type=" + grantType, payload);
    }

    private Session exchangeAt(String path, Map<String, String> payload) {
        try {
            var request = request(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload)))
                .build();
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                if (path.endsWith("grant_type=refresh_token")
                        && (response.statusCode() == 400 || response.statusCode() == 401)) {
                    throw new SessionExpiredException();
                }
                throw signInError(response.statusCode(), response.body());
            }
            return verifyUser(JSON.readTree(response.body()));
        } catch (IOException error) {
            throw new IllegalStateException("Não foi possível concluir o login.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("O login foi interrompido.");
        }
    }

    private Session verifyUser(JsonNode login)
            throws IOException, InterruptedException {
        String token = login == null ? "" : login.path("access_token").asText("");
        String expectedId = login == null ? "" : login.path("user").path("id").asText("");
        if (token.isBlank() || expectedId.isBlank()) {
            throw new IllegalStateException("O Supabase não retornou uma sessão válida.");
        }
        var request = request("/auth/v1/user")
            .header("Authorization", "Bearer " + token)
            .GET().build();
        var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("O Supabase não confirmou a sessão. Entre novamente.");
        }
        var verified = JSON.readTree(response.body());
        String id = verified == null ? "" : verified.path("id").asText("");
        String email = verified == null ? "" : verified.path("email").asText("");
        if (!expectedId.equals(id) || email.isBlank()) {
            throw new IllegalStateException("A conta autenticada não pôde ser confirmada.");
        }
        try {
            String refreshToken = login.path("refresh_token").asText("");
            long expiresIn = Math.max(1, login.path("expires_in").asLong(3600));
            return new Session(UUID.fromString(id), email, token, refreshToken,
                java.time.Instant.now().plusSeconds(Math.min(expiresIn, 86400)));
        } catch (IllegalArgumentException error) {
            throw new IllegalStateException("A conta autenticada não pôde ser confirmada.");
        }
    }

    private static IllegalStateException signInError(int status, String body) {
        if (status == 429) {
            return new IllegalStateException("Aguarde alguns minutos antes de tentar novamente.");
        }
        String code = "";
        try {
            var error = JSON.readTree(body);
            if (error != null) {
                code = error.path("error_code").asText(error.path("code").asText(""));
            }
        } catch (JsonProcessingException ignored) {
            // O serviço também pode retornar um erro sem JSON.
        }
        return new IllegalStateException(switch (code) {
            case "invalid_credentials" -> "E-mail ou senha incorretos.";
            case "email_not_confirmed" -> "Confirme seu e-mail antes de entrar.";
            case "otp_expired", "invalid_otp", "invalid_token" -> "Código inválido ou expirado. Confira ou solicite outro.";
            default -> "Não foi possível concluir o login. Tente novamente.";
        });
    }

    static final class SessionExpiredException extends IllegalStateException {
        SessionExpiredException() { super("Sua sessão expirou. Entre novamente."); }
    }

    static final class Session {
        private final UUID userId;
        private final String email;
        private volatile Credentials credentials;

        Session(UUID userId, String email, String accessToken, String refreshToken, java.time.Instant expiresAt) {
            this.userId = userId;
            this.email = email;
            credentials = new Credentials(accessToken, refreshToken, expiresAt);
        }

        UUID userId() { return userId; }
        String email() { return email; }
        String accessToken() { return credentials.accessToken(); }
        String refreshToken() { return credentials.refreshToken(); }

        boolean needsRefresh(java.time.Instant now) {
            return !credentials.refreshToken().isBlank() && !credentials.expiresAt().isAfter(now.plusSeconds(120));
        }

        void replaceWith(Session renewed) {
            if (!userId.equals(renewed.userId()) || renewed.refreshToken().isBlank())
                throw new SessionExpiredException();
            credentials = renewed.credentials;
        }

        @Override public String toString() { return "Sessão Supabase"; }
        private record Credentials(String accessToken, String refreshToken, java.time.Instant expiresAt) {
            @Override public String toString() { return "Credenciais Supabase"; }
        }
    }
}
