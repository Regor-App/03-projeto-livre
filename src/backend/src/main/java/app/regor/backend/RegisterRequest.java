package app.regor.backend;

public record RegisterRequest(
        String displayName,
        String email,
        String password
) {}
