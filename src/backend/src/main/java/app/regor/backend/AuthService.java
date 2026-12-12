package app.regor.backend;

import app.regor.backend.ApiExceptions.TooManyRequestsException;
import app.regor.backend.ApiExceptions.UnprocessableException;
import app.regor.backend.ApiExceptions.ServiceUnavailableException;
import app.regor.backend.ApiExceptions.UnauthorizedException;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;








@Service
public class AuthService {
    private static final long CACHE_SECONDS = 60;
    private static final int CACHE_LIMIT = 10000;

    private record CachedUser(AuthenticatedUser user, Instant expiresAt) {}

    private final SupabaseGateway supabase;
    private final Map<String, CachedUser> cache = new ConcurrentHashMap<>();

    public AuthService(SupabaseGateway supabase) {
        this.supabase = supabase;
    }

    public void register(RegisterRequest request) {
        String email = Validation.requireEmail(request.email());
        String password = Validation.requirePassword(request.password());
        String displayName = Validation.requireDisplayName(request.displayName());

        Map<String, Object> payload = Map.of(
                "email", email,
                "password", password,
                "data", Map.of("display_name", displayName)
        );
        HttpRequest httpRequest = supabase.publishable("/auth/v1/signup")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(supabase.toJson(payload)))
                .build();

        HttpResponse<String> response = supabase.send(httpRequest);
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return;
        }
        if (status == 429) {
            throw new TooManyRequestsException("Too many attempts, try again later");
        }
        if (status == 400 || status == 422) {
            throw new UnprocessableException("Could not create the account");
        }
        throw new ServiceUnavailableException("Sign-up is unavailable");
    }

    public AuthenticatedUser authenticate(String token) {
        Instant now = Instant.now();
        CachedUser cached = cache.get(token);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.user();
        }

        HttpRequest request = supabase.publishable("/auth/v1/user")
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> response = supabase.send(request);
        int status = response.statusCode();
        if (status == 400 || status == 401 || status == 403) {
            throw new UnauthorizedException("Invalid or expired session");
        }
        if (status != 200) {
            throw new ServiceUnavailableException("Authentication is unavailable");
        }

        AuthenticatedUser user = parseUser(response.body());
        store(token, user, now);
        return user;
    }

    public void deleteUser(UUID userId) {
        HttpRequest request = supabase.secret("/auth/v1/admin/users/" + userId)
                .DELETE()
                .build();
        HttpResponse<String> response = supabase.send(request);
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new ServiceUnavailableException("Could not delete the account");
        }
        cache.entrySet().removeIf((Map.Entry<String, CachedUser> entry) -> entry.getValue().user().id().equals(userId));
    }

    private AuthenticatedUser parseUser(String body) {
        JsonNode node = supabase.parse(body);
        String rawId = node.path("id").asText("");
        String email = node.path("email").asText("");
        try {
            return new AuthenticatedUser(UUID.fromString(rawId), email);
        } catch (IllegalArgumentException exception) {
            throw new UnauthorizedException("Invalid or expired session");
        }
    }

    private void store(String token, AuthenticatedUser user, Instant now) {
        if (cache.size() >= CACHE_LIMIT) {
            cache.entrySet().removeIf((Map.Entry<String, CachedUser> entry) -> entry.getValue().expiresAt().isBefore(now));
        }
        if (cache.size() >= CACHE_LIMIT) {
            cache.clear();
        }
        cache.put(token, new CachedUser(user, now.plusSeconds(CACHE_SECONDS)));
    }
    
    public void evict(String token) {
        if (token != null) {
            cache.remove(token);
        }
    }
}
