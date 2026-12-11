package app.regor.backend;

public record ApiError(
        int status,
        String message
) {}
