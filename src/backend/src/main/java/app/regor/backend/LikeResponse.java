package app.regor.backend;

public record LikeResponse(
        long likeCount,
        boolean liked
) {}
