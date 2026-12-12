package app.regor.desktop;

import java.net.URI;
import java.util.Locale;
import java.util.prefs.Preferences;

final class ServerConfig {
    static final String DEFAULT_URL = "http://localhost:8080";
    private static final String KEY = "server-url";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ServerConfig.class);

    private ServerConfig() {}

    static String defaultUrl() {
        String configured = System.getProperty("regor.api.url", System.getenv("REGOR_API_URL"));
        if (configured != null && !configured.isBlank()) {
            try {
                return normalize(configured);
            } catch (IllegalArgumentException ignored) {
                // Fall back to default localhost URL.
            }
        }
        return DEFAULT_URL;
    }

    static String currentUrl() {
        String saved = PREFS.get(KEY, "");
        if (!saved.isBlank()) {
            try {
                return normalize(saved);
            } catch (IllegalArgumentException ignored) {
                PREFS.remove(KEY);
            }
        }
        return defaultUrl();
    }

    static String save(String rawUrl) {
        String normalized = normalize(rawUrl);
        PREFS.put(KEY, normalized);
        try {
            PREFS.flush();
        } catch (Exception ignored) {}
        return normalized;
    }

    static String reset() {
        PREFS.remove(KEY);
        try {
            PREFS.flush();
        } catch (Exception ignored) {}
        return defaultUrl();
    }

    static String normalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe um endereço válido (ex.: http://localhost:12345).");
        }
        String trimmed = rawUrl.strip().replaceAll("/+$", "");
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(
                    "Endereço inválido. Use o formato http://host:porta (ex.: http://localhost:12345).");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ((!"http".equals(scheme) && !"https".equals(scheme))
                || uri.getHost() == null || uri.getHost().isBlank()
                || uri.getUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "Use http:// ou https:// com um host válido (ex.: http://localhost:12345).");
        }
        return trimmed;
    }
}