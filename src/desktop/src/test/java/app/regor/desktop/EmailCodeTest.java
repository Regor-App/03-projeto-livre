package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmailCodeTest {
    @Test void acceptsSixToEightAsciiDigitsIncludingLeadingZero() {
        for (String value : new String[] {"012345", "0123456", "01234567"}) {
            assertTrue(AuthValidation.isEmailCode(value));
        }
        for (String value : new String[] {null, "", "12345", "123456789", "12345a", " 123456", "１２３４５６"}) {
            assertFalse(AuthValidation.isEmailCode(value));
        }
    }

    @Test void inputAllowsTypingAndPastingEightDigitsWithoutTruncation() {
        assertTrue(AuthValidation.isPartialEmailCode(""));
        assertTrue(AuthValidation.isPartialEmailCode("01234567"));
        assertFalse(AuthValidation.isPartialEmailCode("012345678"));
        assertFalse(AuthValidation.isPartialEmailCode("12a"));
        assertFalse(AuthValidation.isEmailCode("01234"));
    }
}
