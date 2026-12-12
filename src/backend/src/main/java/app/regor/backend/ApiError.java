package app.regor.backend;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        int status,
        String message,
        String code
) {
    public ApiError(int status, String message) {
        this(status, message, null);
    }
}