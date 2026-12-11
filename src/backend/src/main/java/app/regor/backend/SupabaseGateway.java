package app.regor.backend;

import app.regor.backend.ApiExceptions.ServiceUnavailableException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;



@Component
public class SupabaseGateway {
    private final SupabaseConfig config;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public SupabaseGateway(SupabaseConfig config, ObjectMapper mapper) {
        this.config = config;
        this.mapper = mapper;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public SupabaseConfig getConfig() {
        return config;
    }

    public HttpRequest.Builder publishable(String path) {
        return base(path).header("apikey", config.getPublishableKey());
    }

    public HttpRequest.Builder secret(String path) {
        HttpRequest.Builder builder = base(path).header("apikey", config.getSecretKey());
        if (!config.getSecretKey().startsWith("sb_")) {
            builder.header("Authorization", "Bearer " + config.getSecretKey());
        }
        return builder;
    }

    public HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw new ServiceUnavailableException("Could not reach Supabase");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException("Request interrupted");
        }
    }

    public String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize request", exception);
        }
    }

    public JsonNode parse(String body) {
        try {
            return mapper.readTree(body);
        } catch (JsonProcessingException exception) {
            throw new ServiceUnavailableException("Supabase returned an invalid response");
        }
    }

    private HttpRequest.Builder base(String path) {
        return HttpRequest.newBuilder(URI.create(config.getUrl() + path)).timeout(Duration.ofSeconds(20));
    }
}
