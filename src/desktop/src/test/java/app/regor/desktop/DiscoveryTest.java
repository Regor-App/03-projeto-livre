package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiscoveryTest {
    @Test void distinguishesSwipesFromClicks() {
        assertEquals(SwipeDecision.NONE,SwipeDecision.from(0));
        assertEquals(SwipeDecision.NONE,SwipeDecision.from(-94));
        assertEquals(SwipeDecision.LIKE,SwipeDecision.from(95));
        assertEquals(SwipeDecision.IGNORE,SwipeDecision.from(-95));
    }

    @Test void validatesPhotoSlots() {
        assertTrue(SupabaseDiscovery.parsePhotos("[]").isEmpty());
        assertEquals(1,SupabaseDiscovery.parsePhotos("[{\"slot\":1,\"jpeg_base64\":\"abc\"}]").getFirst().slot());
        assertThrows(IllegalStateException.class,()->SupabaseDiscovery.parsePhotos("[{\"slot\":6,\"jpeg_base64\":\"abc\"}]"));
        assertThrows(IllegalStateException.class,()->SupabaseDiscovery.parsePhotos("[{\"slot\":1,\"jpeg_base64\":\"abc\"},{\"slot\":1,\"jpeg_base64\":\"abc\"}]"));
        assertThrows(java.io.IOException.class,()->PhotoCodec.validated("not-a-photo"));
    }
}
