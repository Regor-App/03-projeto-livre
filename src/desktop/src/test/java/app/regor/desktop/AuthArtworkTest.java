package app.regor.desktop;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthArtworkTest {
    @Test
    void originalArtworkIsPackaged() throws IOException {
        for (String name : new String[]{"fundo.png", "ilustracao-login.png", "ilustracao-cadastro.png"}) {
            try (var stream = AuthView.class.getResourceAsStream("auth-art/" + name)) {
                assertNotNull(stream, name);
                assertArrayEquals(new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a}, stream.readNBytes(8), name);
            }
        }
        assertNotNull(AuthView.class.getResource("auth-original.css"));
    }
}
