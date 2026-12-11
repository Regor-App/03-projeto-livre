package app.regor.desktop;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupabaseFriendsTest {
    @Test void statesExposeOnlyAppropriateActions() {
        assertEquals(List.of(SupabaseFriends.Action.REQUEST), SupabaseFriends.State.NONE.actions());
        assertEquals(List.of(SupabaseFriends.Action.ACCEPT, SupabaseFriends.Action.DECLINE), SupabaseFriends.State.INCOMING.actions());
        assertEquals(List.of(SupabaseFriends.Action.CANCEL), SupabaseFriends.State.OUTGOING.actions());
        assertEquals(List.of(SupabaseFriends.Action.REMOVE), SupabaseFriends.State.FRIEND.actions());
        assertTrue(SupabaseFriends.State.UNAVAILABLE.actions().isEmpty());
        assertTrue(SupabaseFriends.State.BLOCKED.actions().isEmpty());
    }

    @Test void readsProfilesWithExplicitRelationship() {
        var result = SupabaseFriends.parsePeople("""
            [{"id":"00000000-0000-0000-0000-000000000001","display_name":"Teste","bio":"","relationship":"incoming"}]
            """);
        assertEquals(1, result.size());
        assertEquals(UUID.fromString("00000000-0000-0000-0000-000000000001"), result.getFirst().id());
        assertEquals(SupabaseFriends.State.INCOMING, result.getFirst().state());
        assertTrue(SupabaseFriends.parsePeople("[]").isEmpty());
    }

    @Test void readsBlockedProfile() {
        var result = SupabaseFriends.parsePeople("""
            [{"id":"00000000-0000-0000-0000-000000000001","display_name":"Teste","bio":"","relationship":"blocked"}]
            """);
        assertEquals(SupabaseFriends.State.BLOCKED, result.getFirst().state());
        assertEquals(5, SupabaseFriends.Reason.values().length);
    }

    @Test void rejectsMalformedAndUnknownState() {
        assertThrows(IllegalStateException.class, () -> SupabaseFriends.parsePeople("{}"));
        assertThrows(IllegalStateException.class, () -> SupabaseFriends.parsePeople("[{}]"));
        assertThrows(IllegalStateException.class, () -> SupabaseFriends.parsePeople("""
            [{"id":"00000000-0000-0000-0000-000000000001","display_name":"Teste","bio":"","relationship":"unexpected"}]
            """));
    }
}
