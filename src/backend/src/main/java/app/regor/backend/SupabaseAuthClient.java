package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;
import app.regor.backend.ApiExceptions.ServiceUnavailableException;
import app.regor.backend.ApiExceptions.TooManyRequestsException;
import app.regor.backend.ApiExceptions.UnauthorizedException;
import app.regor.backend.ApiExceptions.UnprocessableException;
import app.regor.backend.AuthModels.AuthSessionResponse;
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
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SupabaseAuthClient {
    private static final Pattern LOOPBACK_CALLBACK =
            Pattern.compile("^http://127\\.0\\.0\\.1:\\d{1,5}/auth/callback$");
    private static final Pattern PKCE_CHALLENGE = Pattern.compile("^[A-Za-z0-9_-]{43,128}$");
    private static final Pattern EMAIL_CODE = Pattern.compile("^[0-9]{6,8}$");

    private final String url;
    private final String publishableKey;
    private final boolean configured;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public SupabaseAuthClient(
            ObjectMapper mapper,
            @Value("${SUPABASE_URL:}") String url,
            @Value("${SUPABASE_PUBLISHABLE_KEY:}") String publishableKey) {
        this.mapper = mapper;
        this.url = url == null ? "" : url.strip().replaceAll("/+$", "");
        this.publishableKey = publishableKey == null ? "" : publishableKey.strip();
        this.configured = !this.url.isBlank() && !this.publishableKey.isBlank();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public void register(RegisterRequest request) {
        requireConfigured();
        String email = Validation.requireEmail(request.email());
        String password = Validation.requirePassword(request.password());
        String displayName = Validation.requireDisplayName(request.displayName());

        Map<String, Object> payload = Map.of(
                "email", email,
                "password", password,
                "data", Map.of("display_name", displayName)
        );
        HttpResponse<String> response = sendJson("/auth/v1/signup", "POST", payload, null);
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

    public AuthSessionResponse login(String rawEmail, String password) {
        requireConfigured();
        String email = Validation.requireEmail(rawEmail);
        if (password == null || password.isEmpty()) {
            throw new BadRequestException("Password is required");
        }
        return exchange("/auth/v1/token?grant_type=password",
                Map.of("email", email, "password", password), false);
    }

    public AuthSessionResponse refresh(String refreshToken) {
        requireConfigured();
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("Invalid or expired session", "session_expired");
        }
        return exchange("/auth/v1/token?grant_type=refresh_token",
                Map.of("refresh_token", refreshToken.strip()), true);
    }

    public void logout(String accessToken) {
        requireConfigured();
        HttpRequest request = base("/auth/v1/logout?scope=local")
                .header("Authorization", "Bearer " + accessToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        try {
            http.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (IOException ignored) {
            // Client already clears its local session.
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    public URI googleAuthorizeUri(String redirectTo, String codeChallenge) {
        requireConfigured();
        if (redirectTo == null || !LOOPBACK_CALLBACK.matcher(redirectTo).matches()) {
            throw new BadRequestException("Invalid OAuth redirect URL");
        }
        if (codeChallenge == null || !PKCE_CHALLENGE.matcher(codeChallenge).matches()) {
            throw new BadRequestException("Invalid PKCE code challenge");
        }
        String target = url + "/auth/v1/authorize?provider=google"
                + "&redirect_to=" + URLEncoder.encode(redirectTo, StandardCharsets.UTF_8)
                + "&code_challenge=" + URLEncoder.encode(codeChallenge, StandardCharsets.UTF_8)
                + "&code_challenge_method=s256";
        return URI.create(target);
    }

    public AuthSessionResponse exchangeOAuthCode(String code, String verifier) {
        requireConfigured();
        if (code == null || code.isBlank() || verifier == null || verifier.isBlank()) {
            throw new BadRequestException("Authorization code and verifier are required");
        }
        return exchange("/auth/v1/token?grant_type=pkce",
                Map.of("auth_code", code.strip(), "code_verifier", verifier.strip()), false);
    }

    public void sendEmailCode(String rawEmail, boolean recovery) {
        requireConfigured();
        String email = Validation.requireEmail(rawEmail);
        String path = recovery ? "/auth/v1/recover" : "/auth/v1/resend";
        Map<String, Object> payload = recovery
                ? Map.of("email", email)
                : Map.of("email", email, "type", "signup");
        HttpResponse<String> response = sendJson(path, "POST", payload, null);
        checkAccountChange(response, "Could not request verification email");
    }

    public AuthSessionResponse verifyEmailCode(String rawEmail, String rawCode, boolean recovery) {
        requireConfigured();
        String email = Validation.requireEmail(rawEmail);
        String code = rawCode == null ? "" : rawCode.strip();
        if (!EMAIL_CODE.matcher(code).matches()) {
            throw new BadRequestException("Verification code is invalid", "invalid_otp");
        }
        AuthSessionResponse session = exchange("/auth/v1/verify",
                Map.of("email", email, "token", code, "type", recovery ? "recovery" : "email"), false);
        if (!email.equalsIgnoreCase(session.email())) {
            throw new UnauthorizedException("Code belongs to another account", "invalid_otp");
        }
        return session;
    }

    public void updatePassword(String accessToken, String rawPassword) {
        requireConfigured();
        String password = Validation.requirePassword(rawPassword);
        HttpResponse<String> response = sendJson("/auth/v1/user", "PUT",
                Map.of("password", password), accessToken);
        checkAccountChange(response, "Could not update password");
    }

    private AuthSessionResponse exchange(String path, Map<String, Object> payload, boolean isRefresh) {
        HttpResponse<String> response = sendJson(path, "POST", payload, null);
        int status = response.statusCode();
        if (status != 200) {
            if (status == 429) {
                throw new TooManyRequestsException("Too many attempts, try again later");
            }
            if (isRefresh && (status == 400 || status == 401)) {
                throw new UnauthorizedException("Invalid or expired session", "session_expired");
            }
            String errorCode = extractErrorCode(response.body());
            if (status == 400 || status == 401 || status == 403 || status == 422) {
                throw new UnauthorizedException("Authentication failed", errorCode);
            }
            throw new ServiceUnavailableException("Authentication is unavailable");
        }
        return verifyUser(parse(response.body()));
    }

    private AuthSessionResponse verifyUser(JsonNode login) {
        String token = login.path("access_token").asText("");
        String expectedId = login.path("user").path("id").asText("");
        if (token.isBlank() || expectedId.isBlank()) {
            throw new ServiceUnavailableException("Supabase did not return a valid session");
        }
        HttpRequest request = base("/auth/v1/user")
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() != 200) {
            throw new UnauthorizedException("Session could not be confirmed", "session_expired");
        }
        JsonNode verified = parse(response.body());
        String id = verified.path("id").asText("");
        String email = verified.path("email").asText("");
        if (!expectedId.equals(id) || email.isBlank()) {
            throw new UnauthorizedException("Authenticated account could not be verified");
        }
        try {
            String refreshToken = login.path("refresh_token").asText("");
            long expiresIn = Math.max(1, Math.min(login.path("expires_in").asLong(3600), 86400));
            return new AuthSessionResponse(
                    UUID.fromString(id),
                    email,
                    token,
                    refreshToken,
                    expiresIn,
                    url,
                    publishableKey
            );
        } catch (IllegalArgumentException error) {
            throw new UnauthorizedException("Authenticated account could not be verified");
        }
    }

    private void checkAccountChange(HttpResponse<String> response, String failureMessage) {
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return;
        }
        if (status == 429) {
            throw new TooManyRequestsException("Too many attempts, try again later");
        }
        if (status == 401 || status == 403) {
            throw new UnauthorizedException("Invalid or expired session", "session_expired");
        }
        if (status == 400 || status == 422) {
            throw new BadRequestException(failureMessage, extractErrorCode(response.body()));
        }
        throw new ServiceUnavailableException(failureMessage);
    }

    private HttpResponse<String> sendJson(String path, String method, Map<String, Object> payload, String bearer) {
        HttpRequest.Builder builder = base(path)
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(toJson(payload)));
        if (bearer != null && !bearer.isBlank()) {
            builder.header("Authorization", "Bearer " + bearer);
        }
        return send(builder.build());
    }

    private HttpRequest.Builder base(String path) {
        return HttpRequest.newBuilder(URI.create(url + path))
                .timeout(Duration.ofSeconds(20))
                .header("apikey", publishableKey);
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException error) {
            throw new ServiceUnavailableException("Could not reach Supabase");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException("Request interrupted");
        }
    }

    private void requireConfigured() {
        if (!configured) {
            throw new ServiceUnavailableException("Authentication is not configured on the server");
        }
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not serialize request", error);
        }
    }

    private JsonNode parse(String body) {
        try {
            return mapper.readTree(body);
        } catch (JsonProcessingException error) {
            throw new ServiceUnavailableException("Supabase returned an invalid response");
        }
    }

    private String extractErrorCode(String body) {
        try {
            JsonNode node = mapper.readTree(body);
            if (node != null) {
                String code = node.path("error_code").asText(node.path("code").asText(""));
                if (!code.isBlank()) {
                    return code;
                }
            }
        } catch (JsonProcessingException ignored) {
            // Non-JSON error body from upstream.
        }
        return null;
    }
}
