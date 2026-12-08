package app.regor.desktop;

import java.util.regex.Pattern;

final class AuthValidation {
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    private AuthValidation() {}

    static boolean isEmail(String email) {
        return email != null && EMAIL.matcher(email.strip()).matches();
    }

    static boolean isDisplayName(String name) {
        if (name == null) return false;
        String value = name.strip();
        return !value.isBlank() && value.codePointCount(0, value.length()) <= 60;
    }

    static boolean isEmailCode(String code) {
        return code != null && code.matches("[0-9]{6,8}");
    }

    static boolean isPartialEmailCode(String code) {
        return code != null && code.matches("[0-9]{0,8}");
    }

    static boolean isNewPassword(String password) {
        return password != null && password.length() >= 8;
    }
}
