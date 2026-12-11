package app.regor.backend;

import java.time.OffsetDateTime;
import java.util.UUID;



public record CommentResponse(
        UUID id,
        UUID postId,
        ProfileSummary author,
        String body,
        OffsetDateTime createdAt,
        long likeCount,
        boolean likedByMe
) {}
