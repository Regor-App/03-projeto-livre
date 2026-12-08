package app.regor.desktop;

import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConnectionDiagnosticTest {

    @Test void successfulResponse() {
        var result = ConnectionDiagnostic.check(() -> CompletableFuture.completedFuture(true)).join();
        assertEquals(ConnectionDiagnostic.State.AVAILABLE, result.state());
        assertTrue(result.elapsedMs() >= 0);
    }

    @Test void unsuccessfulResponse() {
        var result = ConnectionDiagnostic.check(() -> CompletableFuture.completedFuture(false)).join();
        assertEquals(ConnectionDiagnostic.State.UNAVAILABLE, result.state());
    }

    @Test void reportOmitsSensitiveFailureDetails() {
        var result = ConnectionDiagnostic.check(() -> CompletableFuture.failedFuture(
            new IllegalStateException("secret-token@example.invalid"))).join();
        assertEquals(ConnectionDiagnostic.State.FAILED, result.state());
        String report = ConnectionDiagnostic.report(result);
        assertFalse(report.contains("secret-token"));
        assertFalse(report.contains("http://localhost"));
        assertTrue(report.contains("Falha de comunicação"));
        assertTrue(report.contains(AppVersion.current()));
    }
}
