package app.regor.backend;



public record CreateStoryRequest(
        MediaKind mediaType,
        String mediaPath
) {}
