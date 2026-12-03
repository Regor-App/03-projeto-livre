package app.regor.desktop;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

public final class GoogleSignIn {
    private static final String CALLBACK_PATH = "/auth/callback";
    private static final int CALLBACK_PORT = 53682;
    private static final String CALLBACK_URL = "http://127.0.0.1:" + CALLBACK_PORT + CALLBACK_PATH;
    private static final SecureRandom RANDOM = new SecureRandom();

    public CompletableFuture<SupabaseAuth.Session> signIn() {
        return CompletableFuture.supplyAsync(() ->
            authenticate(SupabaseAuth.fromEnvironment(), Desktop.getDesktop()::browse));
    }

    SupabaseAuth.Session authenticate(SupabaseAuth auth, Browser browser) {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String verifier = base64Url(random);
        var callback = new CompletableFuture<String>();

        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", CALLBACK_PORT), 0);
        } catch (IOException error) {
            throw new IllegalStateException("Feche outra janela do Regor e tente novamente.");
        }

        try {
            server.createContext(CALLBACK_PATH, exchange -> handleCallback(exchange, callback));
            server.start();
            URI authorize = auth.project().resolve("/auth/v1/authorize?provider=google"
                + "&redirect_to=" + URLEncoder.encode(CALLBACK_URL, StandardCharsets.UTF_8)
                + "&code_challenge=" + challenge(verifier) + "&code_challenge_method=s256");
            browser.open(authorize);
            String code = callback.orTimeout(3, TimeUnit.MINUTES).join();
            return auth.exchangeGoogleCode(code, verifier);
        } catch (IOException error) {
            throw new IllegalStateException("Não foi possível concluir o login com Google.");
        } catch (CompletionException error) {
            if (error.getCause() instanceof java.util.concurrent.TimeoutException) {
                throw new IllegalStateException("Tempo de login esgotado. Tente novamente.");
            }
            throw error;
        } finally {
            server.stop(0);
        }
    }

    private static void handleCallback(HttpExchange exchange, CompletableFuture<String> callback)
            throws IOException {
        try (exchange) {
            if (!"GET".equals(exchange.getRequestMethod())
                    || !CALLBACK_PATH.equals(exchange.getRequestURI().getPath())) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            String query = exchange.getRequestURI().getRawQuery();
            String code = parameter(query, "code");
            String error = parameter(query, "error");
            if (code.isBlank() && error.isBlank()) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }

            byte[] response = "Volte ao Regor para ver o resultado do login.".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            exchange.sendResponseHeaders(200, response.length);
            try (var body = exchange.getResponseBody()) {
                body.write(response);
            }
            if (error.isBlank()) {
                callback.complete(code);
            } else {
                callback.completeExceptionally(new IllegalStateException("O Google não autorizou o login."));
            }
        }
    }

    private static String parameter(String query, String name) {
        if (query != null) {
            for (String part : query.split("&")) {
                if (part.startsWith(name + "=")) {
                    return URLDecoder.decode(part.substring(name.length() + 1), StandardCharsets.UTF_8);
                }
            }
        }
        return "";
    }

    private static String challenge(String verifier) {
        try {
            return base64Url(MessageDigest.getInstance("SHA-256")
                .digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 indisponível no Java.");
        }
    }

    private static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    @FunctionalInterface
    interface Browser {
        void open(URI uri) throws IOException;
    }

}
