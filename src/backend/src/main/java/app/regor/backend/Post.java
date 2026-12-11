package app.regor.backend;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Post(
        UUID id,
        UUID userId,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        long impressions
) {}
