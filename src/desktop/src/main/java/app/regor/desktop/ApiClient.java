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
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class ApiClient {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private volatile String baseUrl;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public static ApiClient fromEnvironment() {
        return new ApiClient(ServerConfig.defaultUrl());
    }

    public static ApiClient fromSettings() {
        return new ApiClient(ServerConfig.currentUrl());
    }

    public String baseUrl() {
        return baseUrl;
    }

    public URI baseUri() {
        return URI.create(baseUrl);
    }

    public void setBaseUrl(String newBaseUrl) {
        this.baseUrl = ServerConfig.normalize(newBaseUrl);
    }

    public CompletableFuture<Boolean> checkHealth() {
        return checkHealth(baseUrl);
    }

    public CompletableFuture<Boolean> checkHealth(String targetBaseUrl) {
        try {
            String clean = targetBaseUrl.replaceAll("/+$", "");
            var request = HttpRequest.newBuilder(URI.create(clean + "/api/health"))
                    .timeout(Duration.ofSeconds(60)).GET().build();
            return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .thenApply(response -> response.statusCode() == 200);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    public CompletableFuture<Integer> register(String displayName, String email, String password) {
        try {
            String json = JSON.writeValueAsString(Map.of(
                    "displayName", displayName,
                    "email", email,
                    "password", password
            ));
            var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/register"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .thenApply(HttpResponse::statusCode);
        } catch (JsonProcessingException | IllegalArgumentException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    public CompletableFuture<SupabaseAuth.Session> login(String email, String password) {
        return postForSession("/api/auth/login",
                Map.of("email", email, "password", password),
                "Não foi possível concluir o login. Tente novamente.", false);
    }

    public SupabaseAuth.Session refreshBlocking(String refreshToken) {
        return postForSessionBlocking("/api/auth/refresh",
                Map.of("refreshToken", refreshToken),
                "Sua sessão expirou. Entre novamente.", true);
    }

    public void logoutBlocking(String accessToken) {
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/logout"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + accessToken)
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            client.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (IOException ignored) {
            // Local credential is already cleared.
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    public URI googleOAuthUri(String redirectTo, String codeChallenge) {
        return URI.create(baseUrl + "/api/auth/oauth/google"
                + "?redirect_to=" + URLEncoder.encode(redirectTo, StandardCharsets.UTF_8)
                + "&code_challenge=" + URLEncoder.encode(codeChallenge, StandardCharsets.UTF_8));
    }

    public SupabaseAuth.Session exchangeOAuthCodeBlocking(String code, String codeVerifier) {
        return postForSessionBlocking("/api/auth/oauth/exchange",
                Map.of("code", code, "codeVerifier", codeVerifier),
                "Não foi possível concluir o login com Google.", false);
    }

    public CompletableFuture<Void> sendEmailCode(String email, boolean recovery) {
        return sendVoid("/api/auth/email-code/send", "POST",
                Map.of("email", email, "recovery", recovery), null,
                "Não foi possível solicitar o e-mail. Confira o endereço e tente novamente.");
    }

    public CompletableFuture<SupabaseAuth.Session> verifyEmailCode(String email, String code, boolean recovery) {
        if (!AuthValidation.isEmail(email) || !AuthValidation.isEmailCode(code)) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Informe um e-mail e um código válidos."));
        }
        return postForSession("/api/auth/email-code/verify",
                Map.of("email", email, "code", code, "recovery", recovery),
                "Código inválido ou expirado. Confira ou solicite outro.", false);
    }

    public CompletableFuture<Void> updatePassword(String accessToken, String newPassword) {
        return sendVoid("/api/auth/password", "PUT",
                Map.of("password", newPassword), accessToken,
                "Não foi possível salvar a senha. Escolha outra ou solicite um novo código.");
    }

    private CompletableFuture<SupabaseAuth.Session> postForSession(
            String path, Map<String, ?> payload, String fallback, boolean isRefresh) {
        return CompletableFuture.supplyAsync(() -> postForSessionBlocking(path, payload, fallback, isRefresh));
    }

    private SupabaseAuth.Session postForSessionBlocking(
            String path, Map<String, ?> payload, String fallback, boolean isRefresh) {
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload)))
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw mapError(response.statusCode(), response.body(), fallback, isRefresh);
            }
            return parseSession(response.body());
        } catch (IOException error) {
            throw new IllegalStateException("Não foi possível conectar ao servidor (" + baseUrl + ").");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("A solicitação foi interrompida.");
        }
    }

    private CompletableFuture<Void> sendVoid(
            String path, String method, Map<String, ?> payload, String bearer, String fallback) {
        return CompletableFuture.runAsync(() -> {
            try {
                var builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .timeout(Duration.ofSeconds(20))
                        .header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload)));
                if (bearer != null && !bearer.isBlank()) {
                    builder.header("Authorization", "Bearer " + bearer);
                }
                var response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    throw mapError(response.statusCode(), response.body(), fallback, false);
                }
            } catch (IOException error) {
                throw new IllegalStateException("Não foi possível conectar ao servidor (" + baseUrl + ").");
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("A solicitação foi interrompida.");
            }
        });
    }

    private static SupabaseAuth.Session parseSession(String body) {
        try {
            JsonNode node = JSON.readTree(body);
            String rawId = node.path("userId").asText("");
            String email = node.path("email").asText("");
            String accessToken = node.path("accessToken").asText("");
            String refreshToken = node.path("refreshToken").asText("");
            long expiresIn = Math.max(1, Math.min(node.path("expiresIn").asLong(3600), 86400));
            String supabaseUrl = node.path("supabaseUrl").asText("");
            String supabaseKey = node.path("supabasePublishableKey").asText("");
            if (rawId.isBlank() || email.isBlank() || accessToken.isBlank()) {
                throw new IllegalStateException("O servidor não retornou uma sessão válida.");
            }
            return new SupabaseAuth.Session(
                    UUID.fromString(rawId),
                    email,
                    accessToken,
                    refreshToken,
                    Instant.now().plusSeconds(expiresIn),
                    supabaseUrl,
                    supabaseKey
            );
        } catch (JsonProcessingException | IllegalArgumentException error) {
            throw new IllegalStateException("A resposta de autenticação do servidor é inválida.");
        }
    }

    private static IllegalStateException mapError(int status, String body, String fallback, boolean isRefresh) {
        if (status == 429) {
            return new IllegalStateException("Aguarde alguns minutos antes de tentar novamente.");
        }
        if (status == 503) {
            return new IllegalStateException("Autenticação indisponível no servidor.");
        }
        String code = "";
        try {
            JsonNode node = JSON.readTree(body);
            if (node != null) {
                code = node.path("code").asText("");
            }
        } catch (JsonProcessingException ignored) {}
        if ("session_expired".equals(code) || (isRefresh && (status == 400 || status == 401))) {
            return new SupabaseAuth.SessionExpiredException();
        }
        return new IllegalStateException(switch (code) {
            case "invalid_credentials" -> "E-mail ou senha incorretos.";
            case "email_not_confirmed" -> "Confirme seu e-mail antes de entrar.";
            case "otp_expired", "invalid_otp", "invalid_token" ->
                    "Código inválido ou expirado. Confira ou solicite outro.";
            default -> fallback;
        });
    }
}