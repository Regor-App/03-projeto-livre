package app.regor.backend;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ProfileResponse(
        UUID id,
        String username,
        String displayName,
        String bio,
        String avatarUrl,
        boolean discoverable,
        boolean privateAccount,
        boolean online,
        long followerCount,
        long followingCount,
        long postCount,
        String relationship,
        OffsetDateTime createdAt
) {}
