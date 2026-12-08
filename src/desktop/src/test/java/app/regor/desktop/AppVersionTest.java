package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppVersionTest {
    @Test
    void buildIncludesResolvedVersion() {
        assertTrue(AppVersion.current().matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-SNAPSHOT)?"));
    }
}
