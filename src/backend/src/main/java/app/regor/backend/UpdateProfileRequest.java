package app.regor.backend;

public record UpdateProfileRequest(
        String username,
        String displayName,
        String bio,
        String avatarPath,
        Boolean discoverable,
        Boolean privateAccount
) {}
