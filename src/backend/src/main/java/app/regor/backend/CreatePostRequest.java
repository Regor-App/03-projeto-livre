package app.regor.backend;

import java.util.List;



public record CreatePostRequest(
        String description,
        List<MediaInput> media
) {}
