package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;



public final class Validation {
    public static final int MAX_DISPLAY_NAME = 60;
    public static final int MAX_BIO = 160;
    public static final int MAX_POST_DESCRIPTION = 2200;
    public static final int MAX_COMMENT = 1000;

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9_.]{3,32}");

    private Validation() {}

    public static int length(String value) {
        return value.codePointCount(0, value.length());
    }

    public static String requireEmail(String email) {
        if (email == null) {
            throw new BadRequestException("Email is required");
        }
        String value = email.strip();
        if (value.length() > 128 || !EMAIL.matcher(value).matches()) {
            throw new BadRequestException("Email is invalid");
        }
        return value;
    }

    public static String requirePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new BadRequestException("Password must have at least 8 characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Password is too long");
        }
        return password;
    }

    public static String requireDisplayName(String displayName) {
        if (displayName == null) {
            throw new BadRequestException("Display name is required");
        }
        String value = displayName.strip();
        if (value.isEmpty() || length(value) > MAX_DISPLAY_NAME) {
            throw new BadRequestException("Display name must have 1 to " + MAX_DISPLAY_NAME + " characters");
        }
        return value;
    }

    public static String optionalUsername(String username) {
        if (username == null) {
            return null;
        }
        String value = username.strip().toLowerCase();
        if (!USERNAME.matcher(value).matches()) {
            throw new BadRequestException("Username must have 3 to 32 characters: a-z, 0-9, underscore or dot");
        }
        return value;
    }

    public static String optionalText(String value, int max, String field) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        if (length(stripped) > max) {
            throw new BadRequestException(field + " must have at most " + max + " characters");
        }
        return stripped;
    }

    public static String requireText(String value, int max, String field) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " is required");
        }
        return optionalText(value, max, field);
    }

    public static int clampLimit(Integer limit, int fallback, int max) {
        if (limit == null) {
            return fallback;
        }
        if (limit < 1) {
            return 1;
        }
        if (limit > max) {
            return max;
        }
        return limit;
    }

    public static int clampOffset(Integer offset) {
        if (offset == null || offset < 0) {
            return 0;
        }
        return offset;
    }
}
