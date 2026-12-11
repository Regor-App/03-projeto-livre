package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DesktopBootstrapTest {
    @Test void matchesJdkArchitecture() {
        assertEquals("win", DesktopBootstrap.classifier("Windows 11", "amd64"));
        assertEquals("mac", DesktopBootstrap.classifier("Mac OS X", "x86_64"));
        assertEquals("mac-aarch64", DesktopBootstrap.classifier("Mac OS X", "aarch64"));
        assertEquals("linux", DesktopBootstrap.classifier("Linux", "amd64"));
        assertThrows(IllegalArgumentException.class, () -> DesktopBootstrap.classifier("Linux", "aarch64"));
    }
}
