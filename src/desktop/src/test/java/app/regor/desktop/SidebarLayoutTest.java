package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SidebarLayoutTest {
    @Test
    void narrowWindowAlwaysUsesCompactNavigation() {
        assertTrue(SidebarLayout.isCompact(800, false));
        assertTrue(SidebarLayout.isCompact(959, false));
        assertFalse(SidebarLayout.isCompact(960, false));
    }

    @Test
    void widerWindowRespectsStoredPreference() {
        assertTrue(SidebarLayout.isCompact(1200, true));
        assertFalse(SidebarLayout.isCompact(1200, false));
        assertFalse(SidebarLayout.isCompact(0, false));
    }

    @Test
    void compactModeReclaimsContentWidth() {
        assertEquals(76.0, SidebarLayout.width(true));
        assertEquals(224.0, SidebarLayout.width(false));
    }
}
