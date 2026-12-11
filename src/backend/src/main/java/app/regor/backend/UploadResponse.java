package app.regor.backend;

public record UploadResponse(
        String mediaPath,
        MediaKind mediaType,
        String url
) {}
