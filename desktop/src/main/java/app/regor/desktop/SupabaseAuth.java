package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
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
        String url = System.getenv("SUPABASE_URL");
        String key = System.getenv("SUPABASE_PUBLISHABLE_KEY");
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

    static CompletableFuture<Session> signInWithPassword(String email, String password) {
        return CompletableFuture.supplyAsync(() -> fromEnvironment().authenticatePassword(email, password));
    }

    Session authenticatePassword(String email, String password) {
        return exchange("password", Map.of("email", email, "password", password));
    }

    Session exchangeGoogleCode(String code, String verifier) {
        return exchange("pkce", Map.of("auth_code", code, "code_verifier", verifier));
    }

    private Session exchange(String grantType, Map<String, String> payload) {
        try {
            var request = HttpRequest.newBuilder(project.resolve("/auth/v1/token?grant_type=" + grantType))
                .timeout(Duration.ofSeconds(15))
                .header("apikey", publishableKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload)))
                .build();
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw signInError(response.statusCode(), response.body());
            }
            var result = JSON.readTree(response.body());
            String email = result == null ? "" : result.path("user").path("email").asText("");
            String token = result == null ? "" : result.path("access_token").asText("");
            if (email.isBlank() || token.isBlank()) {
                throw new IllegalStateException("O Supabase não retornou uma sessão válida.");
            }
            return new Session(email, token);
        } catch (IOException error) {
            throw new IllegalStateException("Não foi possível concluir o login.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("O login foi interrompido.");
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
            default -> "Não foi possível concluir o login. Tente novamente.";
        });
    }

    record Session(String email, String accessToken) {
        @Override
        public String toString() {
            return "Sessão Supabase";
        }
    }
}
