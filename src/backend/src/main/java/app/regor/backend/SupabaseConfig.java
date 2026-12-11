package app.regor.backend;

import org.springframework.stereotype.Component;

@Component
public class SupabaseConfig {
    private final String url;
    private final String publishableKey;
    private final String secretKey;
    private final String bucket;

    public SupabaseConfig() {
        this.url = readRequired("SUPABASE_URL").replaceAll("/+$", "");
        this.publishableKey = readRequired("SUPABASE_PUBLISHABLE_KEY");
        this.secretKey = readRequired("SUPABASE_SECRET_KEY");
        this.bucket = readOptional("SUPABASE_STORAGE_BUCKET", "media");
        if (!url.startsWith("https://")) {
            throw new IllegalStateException("SUPABASE_URL must use https");
        }
    }

    public String getUrl() {
        return url;
    }

    public String getPublishableKey() {
        return publishableKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public String getBucket() {
        return bucket;
    }

    private static String readRequired(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing environment variable " + name);
        }
        return value.strip();
    }

    private static String readOptional(String name, String fallback) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.strip();
    }
}
