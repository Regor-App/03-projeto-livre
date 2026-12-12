package app.regor.backend;

import app.regor.backend.ApiExceptions.UnauthorizedException;
import app.regor.backend.AuthModels.AuthSessionResponse;
import app.regor.backend.AuthModels.EmailCodeSendRequest;
import app.regor.backend.AuthModels.EmailCodeVerifyRequest;
import app.regor.backend.AuthModels.LoginRequest;
import app.regor.backend.AuthModels.OAuthExchangeRequest;
import app.regor.backend.AuthModels.RefreshRequest;
import app.regor.backend.AuthModels.UpdatePasswordRequest;
import java.net.URI;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final String BEARER = "Bearer ";

    private final SupabaseAuthClient authClient;
    private final ObjectProvider<AuthService> authService;

    public AuthController(SupabaseAuthClient authClient, ObjectProvider<AuthService> authService) {
        this.authClient = authClient;
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(@RequestBody RegisterRequest request) {
        authClient.register(request);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/login")
    public AuthSessionResponse login(@RequestBody LoginRequest request) {
        return authClient.login(request.email(), request.password());
    }

    @PostMapping("/refresh")
    public AuthSessionResponse refresh(@RequestBody RefreshRequest request) {
        return authClient.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String token = requireBearer(authorization);
        authService.ifAvailable(service -> service.evict(token));
        authClient.logout(token);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/oauth/google")
    public ResponseEntity<Void> googleOAuth(
            @RequestParam("redirect_to") String redirectTo,
            @RequestParam("code_challenge") String codeChallenge) {
        URI location = authClient.googleAuthorizeUri(redirectTo, codeChallenge);
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }

    @PostMapping("/oauth/exchange")
    public AuthSessionResponse exchangeOAuth(@RequestBody OAuthExchangeRequest request) {
        return authClient.exchangeOAuthCode(request.code(), request.codeVerifier());
    }

    @PostMapping("/email-code/send")
    public ResponseEntity<Void> sendEmailCode(@RequestBody EmailCodeSendRequest request) {
        authClient.sendEmailCode(request.email(), request.recovery());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/email-code/verify")
    public AuthSessionResponse verifyEmailCode(@RequestBody EmailCodeVerifyRequest request) {
        return authClient.verifyEmailCode(request.email(), request.code(), request.recovery());
    }

    @PutMapping("/password")
    public ResponseEntity<Void> updatePassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody UpdatePasswordRequest request) {
        String token = requireBearer(authorization);
        authClient.updatePassword(token, request.password());
        return ResponseEntity.noContent().build();
    }

    private static String requireBearer(String header) {
        if (header == null || !header.startsWith(BEARER)) {
            throw new UnauthorizedException("Missing bearer token");
        }
        String token = header.substring(BEARER.length()).strip();
        if (token.isEmpty()) {
            throw new UnauthorizedException("Missing bearer token");
        }
        return token;
    }
}