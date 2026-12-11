package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupabaseNotificationsTest {
    @Test void parsesUnreadCount() {
        assertEquals(0L, SupabaseNotifications.parseCount("0"));
        assertEquals(15L, SupabaseNotifications.parseCount("15"));
        assertThrows(IllegalStateException.class, () -> SupabaseNotifications.parseCount("-1"));
        assertThrows(IllegalStateException.class, () -> SupabaseNotifications.parseCount("\"3\""));
    }

    @Test void parsesNotice() {
        var items = SupabaseNotifications.parse("""
            [{"id":"00000000-0000-0000-0000-000000000001","sender_name":"Teste","kind":"friend_request","created_at":"2026-12-11T03:00:00+00:00","is_read":false}]
            """);
        assertEquals(1, items.size());
        assertEquals(SupabaseNotifications.Kind.REQUEST, items.getFirst().kind());
        assertFalse(items.getFirst().read());
        assertEquals("Teste enviou uma solicitação de amizade.", items.getFirst().description());
        assertTrue(SupabaseNotifications.parse("[]").isEmpty());
    }

    @Test void rejectsMalformedNotices() {
        assertThrows(IllegalStateException.class, () -> SupabaseNotifications.parse("[{}]"));
        assertThrows(IllegalStateException.class, () -> SupabaseNotifications.parse("{}"));
        assertThrows(IllegalStateException.class, () -> SupabaseNotifications.parse("""
            [{"id":"00000000-0000-0000-0000-000000000001","sender_name":"Teste","kind":"unexpected","created_at":"2026-12-11T03:00:00+00:00","is_read":false}]
            """));
    }
}
