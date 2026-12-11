package app.regor.backend;

import java.time.OffsetDateTime;
import java.util.UUID;



public record PostMedia(
        UUID id,
        UUID postId,
        MediaKind mediaType,
        String mediaPath,
        String url,
        OffsetDateTime createdAt
) {
    public PostMedia withUrl(String newUrl) {
        return new PostMedia(id, postId, mediaType, mediaPath, newUrl, createdAt);
    }
}
