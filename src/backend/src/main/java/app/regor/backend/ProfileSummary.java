package app.regor.backend;

import java.util.UUID;

public record ProfileSummary(
        UUID id,
        String username,
        String displayName,
        String bio,
        String avatarUrl
) {}
