package app.regor.desktop;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SessionPersistenceTest {
    @Test void refreshReplacesCredentialsWithoutChangingIdentity() {
        var id = UUID.randomUUID();
        var now = Instant.parse("2026-12-11T00:00:00Z");
        var session = new SupabaseAuth.Session(id, "teste@example.com", "first", "refresh1", now.plusSeconds(90));
        assertTrue(session.needsRefresh(now));
        session.replaceWith(new SupabaseAuth.Session(id, "teste@example.com", "second", "refresh2", now.plusSeconds(3600)));
        assertEquals("second", session.accessToken());
        assertEquals("refresh2", session.refreshToken());
        assertFalse(session.needsRefresh(now));
        assertThrows(SupabaseAuth.SessionExpiredException.class, () -> session.replaceWith(
            new SupabaseAuth.Session(UUID.randomUUID(), "other@example.com", "third", "refresh3", now)));
        assertFalse(session.toString().contains("refresh2"));
    }

    @Test void vaultScopesCredentialsToProject() throws Exception {
        assertEquals(SessionVault.scopeFor(URI.create("https://a.example.com")),
            SessionVault.scopeFor(URI.create("https://a.example.com/")));
        assertNotEquals(SessionVault.scopeFor(URI.create("https://a.example.com")),
            SessionVault.scopeFor(URI.create("https://b.example.com")));
        assertEquals("test-token", SessionVault.decode(SessionVault.encode("test-token")));
        assertThrows(java.io.IOException.class, () -> SessionVault.decode("invalid;command"));
    }
}
