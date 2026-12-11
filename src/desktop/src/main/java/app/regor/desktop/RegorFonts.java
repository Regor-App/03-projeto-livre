package app.regor.desktop;

import javafx.scene.text.Font;

/** Loads the bundled Plus Jakarta Sans family (SIL OFL 1.1) used by the stylesheets. */
final class RegorFonts {
    private static final String[] WEIGHTS = {"Regular", "Medium", "SemiBold", "Bold", "ExtraBold"};
    private static boolean loaded;

    private RegorFonts() {}

    static synchronized void load() {
        if (loaded) return;
        loaded = true;
        for (var weight : WEIGHTS) {
            try (var stream = RegorFonts.class.getResourceAsStream("fonts/PlusJakartaSans-" + weight + ".ttf")) {
                if (stream != null) Font.loadFont(stream, 14);
            } catch (Exception ignored) {
                // Stylesheets fall back to the system font.
            }
        }
    }
}
