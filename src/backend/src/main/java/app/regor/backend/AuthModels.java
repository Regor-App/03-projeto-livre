package app.regor.backend;

import java.util.UUID;

public final class AuthModels {
    private AuthModels() {}

    public record LoginRequest(String email, String password) {}

    public record RefreshRequest(String refreshToken) {}

    public record OAuthExchangeRequest(String code, String codeVerifier) {}

    public record EmailCodeSendRequest(String email, boolean recovery) {}

    public record EmailCodeVerifyRequest(String email, String code, boolean recovery) {}

    public record UpdatePasswordRequest(String password) {}

    public record AuthSessionResponse(
            UUID userId,
            String email,
            String accessToken,
            String refreshToken,
            long expiresIn,
            String supabaseUrl,
            String supabasePublishableKey
    ) {}
}
