package app.regor.backend;

import java.time.OffsetDateTime;
import java.util.UUID;




public record StoryResponse(
        UUID id,
        ProfileSummary author,
        MediaKind mediaType,
        String mediaUrl,
        OffsetDateTime expiresAt,
        OffsetDateTime createdAt,
        boolean viewedByMe,
        long likeCount,
        boolean likedByMe
) {}
