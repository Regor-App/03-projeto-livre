package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class ApiClient {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public static ApiClient fromEnvironment() {
        String url = System.getProperty("regor.api.url", System.getenv("REGOR_API_URL"));
        return new ApiClient(url == null || url.isBlank() ? "http://localhost:8080" : url);
    }

    public CompletableFuture<Boolean> checkHealth() {
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/health"))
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
}
