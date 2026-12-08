package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CallbackPageTest {
    @Test
    void receivedPageDoesNotClaimSessionWasAuthenticated() {
        String page = CallbackPage.render(CallbackPage.State.RECEIVED);
        assertTrue(page.contains("Retorno recebido."));
        assertTrue(page.contains("confirmar a sessão"));
        assertFalse(page.contains("Login concluído"));
    }

    @Test
    void failureStatesAreDistinct() {
        assertTrue(CallbackPage.render(CallbackPage.State.DENIED).contains("Autenticação não autorizada."));
        assertTrue(CallbackPage.render(CallbackPage.State.INVALID).contains("Retorno inválido."));
        assertTrue(CallbackPage.render(CallbackPage.State.EXPIRED).contains("já foi encerrada"));
    }

    @Test
    void allPagesAreSelfContainedAndResponsive() {
        for (var state : CallbackPage.State.values()) {
            String page = CallbackPage.render(state);
            assertTrue(page.contains("<!doctype html>"));
            assertTrue(page.contains("lang=\"pt-BR\""));
            assertTrue(page.contains("name=\"viewport\""));
            assertTrue(page.contains("prefers-color-scheme"));
            assertFalse(page.contains("<header>"));
            assertFalse(page.contains("class=\"brand\""));
            assertFalse(page.contains("<script"));
            assertFalse(page.contains("https://"));
        }
    }
}
