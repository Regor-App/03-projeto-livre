package app.regor.backend;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;

public final class SqlSupport {

    private SqlSupport() {}

    public static String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    public static String likePattern(String search) {
        String escaped = search.strip()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public static OffsetDateTime cursor(Instant before) {
        if (before == null) {
            return OffsetDateTime.now().plusDays(1);
        }
        return OffsetDateTime.ofInstant(before, ZoneOffset.UTC);
    }
}
