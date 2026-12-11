package app.regor.backend;

import java.util.List;



public record PostResponse(
        Post post,
        ProfileSummary author,
        List<PostMedia> media,
        long likeCount,
        long commentCount,
        boolean likedByMe
) {}
