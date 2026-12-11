package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupabaseMessagesTest {
    @Test void emptyLists() {
        assertTrue(SupabaseMessages.parseContacts("[]").isEmpty());
        assertTrue(SupabaseMessages.parseThread("[]").isEmpty());
    }

    @Test void rejectsMalformedResponses() {
        assertThrows(IllegalStateException.class, () -> SupabaseMessages.parseContacts("{}"));
        assertThrows(IllegalStateException.class, () -> SupabaseMessages.parseContacts("[{}]"));
        assertThrows(IllegalStateException.class, () -> SupabaseMessages.parseThread("[{}]"));
    }

    @Test void contactUnreadCount() {
        var result=SupabaseMessages.parseContacts("""
            [{"id":"00000000-0000-4000-8000-000000000001","display_name":"Contato de teste","unread":2}]
            """);
        assertEquals(2,result.getFirst().unread());
    }

    @Test void messageFields() {
        var result=SupabaseMessages.parseThread("""
            [{"id":"00000000-0000-4000-8000-000000000002","body":"Trabalho de informática","mine":true,"created_at":"2026-12-11T00:00:00Z","is_read":false}]
            """);
        assertTrue(result.getFirst().mine());
        assertFalse(result.getFirst().read());
        assertEquals("Trabalho de informática",result.getFirst().body());
    }
}
