package app.regor.desktop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthValidationTest {
    @Test
    void validatesEmail() {
        assertTrue(AuthValidation.isEmail("  pessoa@example.com  "));
        assertTrue(AuthValidation.isEmail("pessoa+teste@example.com"));
        assertFalse(AuthValidation.isEmail(null));
        assertFalse(AuthValidation.isEmail("pessoa"));
        assertFalse(AuthValidation.isEmail("a@@example.com"));
        assertFalse(AuthValidation.isEmail("a b@example.com"));
        assertFalse(AuthValidation.isEmail("a@example"));
    }

    @Test
    void validatesDisplayNameUsingUnicodeCodePoints() {
        assertFalse(AuthValidation.isDisplayName(null));
        assertFalse(AuthValidation.isDisplayName("   "));
        assertTrue(AuthValidation.isDisplayName("Nome de teste"));
        assertTrue(AuthValidation.isDisplayName("a".repeat(60)));
        assertFalse(AuthValidation.isDisplayName("a".repeat(61)));
        assertTrue(AuthValidation.isDisplayName("\uD83D\uDE00".repeat(60)));
        assertFalse(AuthValidation.isDisplayName("\uD83D\uDE00".repeat(61)));
    }

    @Test
    void validatesMinimumPasswordLength() {
        assertFalse(AuthValidation.isNewPassword(null));
        assertFalse(AuthValidation.isNewPassword("1234567"));
        assertTrue(AuthValidation.isNewPassword("12345678"));
    }
}
