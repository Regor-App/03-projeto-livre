package app.regor.backend;

import java.util.UUID;

public record FollowResponse(
        UUID userId,
        String status
) {}
