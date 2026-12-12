package app.regor.backend;

import org.springframework.http.HttpStatus;

public final class ApiExceptions {

    private ApiExceptions() {}

    public static class ApiException extends RuntimeException {
        private final HttpStatus status;
        private final String code;

        public ApiException(HttpStatus status, String message) {
            this(status, message, null);
        }

        public ApiException(HttpStatus status, String message, String code) {
            super(message);
            this.status = status;
            this.code = code;
        }

        public HttpStatus getStatus() {
            return status;
        }

        public String getCode() {
            return code;
        }
    }

    public static class UnauthorizedException extends ApiException {
        public UnauthorizedException(String message) {
            super(HttpStatus.UNAUTHORIZED, message);
        }

        public UnauthorizedException(String message, String code) {
            super(HttpStatus.UNAUTHORIZED, message, code);
        }
    }

    public static class BadRequestException extends ApiException {
        public BadRequestException(String message) {
            super(HttpStatus.BAD_REQUEST, message);
        }

        public BadRequestException(String message, String code) {
            super(HttpStatus.BAD_REQUEST, message, code);
        }
    }

    public static class ForbiddenException extends ApiException {
        public ForbiddenException(String message) {
            super(HttpStatus.FORBIDDEN, message);
        }
    }

    public static class NotFoundException extends ApiException {
        public NotFoundException(String message) {
            super(HttpStatus.NOT_FOUND, message);
        }
    }

    public static class ConflictException extends ApiException {
        public ConflictException(String message) {
            super(HttpStatus.CONFLICT, message);
        }
    }

    public static class UnprocessableException extends ApiException {
        public UnprocessableException(String message) {
            super(HttpStatus.UNPROCESSABLE_ENTITY, message);
        }
    }

    public static class TooManyRequestsException extends ApiException {
        public TooManyRequestsException(String message) {
            super(HttpStatus.TOO_MANY_REQUESTS, message);
        }
    }

    public static class ServiceUnavailableException extends ApiException {
        public ServiceUnavailableException(String message) {
            super(HttpStatus.SERVICE_UNAVAILABLE, message);
        }
    }
}
