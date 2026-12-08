package app.regor.desktop;

/** Layout decisions kept independent of JavaFX for regression tests. */
final class SidebarLayout {
    private static final double COMPACT_THRESHOLD = 960;
    private SidebarLayout() {}

    static boolean requiresCompact(double sceneWidth) {
        return sceneWidth > 0 && sceneWidth < COMPACT_THRESHOLD;
    }

    static boolean isCompact(double sceneWidth, boolean preferredCompact) {
        return preferredCompact || requiresCompact(sceneWidth);
    }

    static double width(boolean compact) {
        return compact ? 76 : 224;
    }
}
