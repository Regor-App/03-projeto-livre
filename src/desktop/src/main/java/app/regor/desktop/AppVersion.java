package app.regor.desktop;

import java.io.IOException;
import java.util.Properties;

final class AppVersion {
    private static final String CURRENT = load();
    private AppVersion() {}

    static String current() {
        return CURRENT;
    }

    private static String load() {
        try (var input = AppVersion.class.getResourceAsStream("/regor-version.properties")) {
            if (input != null) {
                var properties = new Properties();
                properties.load(input);
                String version = properties.getProperty("version", "").strip();
                if (version.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-SNAPSHOT)?")) return version;
            }
        } catch (IOException ignored) {
            // Version metadata should not prevent startup.
        }
        return "desenvolvimento";
    }
}
