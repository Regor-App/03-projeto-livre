package app.regor.desktop;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegistrationSessionTest {
    @Test void validOtpSessionDoesNotRepeatPasswordLogin() {
        var called = new AtomicBoolean();
        var result = RegistrationSession.complete(
            () -> CompletableFuture.completedFuture("otp-session"),
            () -> { called.set(true); return CompletableFuture.completedFuture("password-session"); });
        assertEquals("otp-session", result.join());
        assertFalse(called.get());
    }

    @Test void recoversOnlyWithSuccessfulPasswordAuthentication() {
        var result = RegistrationSession.complete(
            () -> CompletableFuture.<String>failedFuture(new IllegalStateException("OTP consumed")),
            () -> CompletableFuture.completedFuture("verified-password-session"));
        assertEquals("verified-password-session", result.join());
    }

    @Test void rejectedOtpAndPasswordCannotOpenDashboard() {
        var result = RegistrationSession.complete(
            () -> CompletableFuture.<String>failedFuture(new IllegalStateException("OTP rejected")),
            () -> CompletableFuture.<String>failedFuture(new IllegalStateException("Password rejected")));
        assertThrows(CompletionException.class, result::join);
    }
}
