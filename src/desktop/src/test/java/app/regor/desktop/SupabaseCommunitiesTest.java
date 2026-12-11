package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupabaseCommunitiesTest {
    @Test void parsesCatalogAndMembership() {
        var items = SupabaseCommunities.parseCommunities("""
            [{"slug":"design","title":"Design","description":"Estudos","joined":true},
             {"slug":"ciencias","title":"Ciências","description":"Pesquisa","joined":false}]
            """);
        assertEquals(2, items.size());
        assertTrue(items.getFirst().joined());
        assertFalse(items.getLast().joined());
    }

    @Test void rejectsMalformedCatalog() {
        assertThrows(IllegalStateException.class, () -> SupabaseCommunities.parseCommunities("{}"));
        assertThrows(IllegalStateException.class, () -> SupabaseCommunities.parseCommunities("""
            [{"slug":"design","title":"Design","description":"Estudos","joined":"true"}]
            """));
    }

    @Test void parsesNotices() {
        var notices = SupabaseCommunities.parseNotices("""
            [{"id":"00000000-0000-4000-8000-000000000001","title":"Aviso","body":"Estudos","published_at":"2026-12-11T12:00:00Z"}]
            """);
        assertEquals("Estudos", notices.getFirst().body());
        assertTrue(SupabaseCommunities.parseNotices("[]").isEmpty());
        assertThrows(IllegalStateException.class, () -> SupabaseCommunities.parseNotices("[{}]"));
    }
}
