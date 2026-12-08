package app.regor.desktop;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmailCodeTest {
    @Test void acceptsOnlySixAsciiDigitsIncludingLeadingZero() {
        assertTrue(AuthValidation.isEmailCode("012345"));
        for (String value : new String[] {null, "", "12345", "1234567", "12345a", " 123456", "１２３４５６"})
            assertFalse(AuthValidation.isEmailCode(value));
    }
}
