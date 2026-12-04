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
import java.util.concurrent.TimeoutException;

public final class GoogleSignIn {

    public static final int TIMEOUT_SECONDS = 60;

    private static final String CALLBACK_PATH = "/auth/callback";
    private static final int CALLBACK_PORT = 53682;

    private static final String CALLBACK_URL =
            "http://127.0.0.1:" + CALLBACK_PORT + CALLBACK_PATH;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CompletableFuture<String> callback =
            new CompletableFuture<>();

    private final CompletableFuture<SupabaseAuth.Session> result =
            new CompletableFuture<>();

    private volatile IllegalStateException abortReason;

    private HttpServer server;
    private boolean started;

    public synchronized CompletableFuture<SupabaseAuth.Session> signIn() {
        return start(() -> authenticate(SupabaseAuth.fromEnvironment(), GoogleSignIn::openBrowser));
    }

    synchronized CompletableFuture<SupabaseAuth.Session> recover(String email, Runnable onEmailSent) {
        return start(() -> {
            var auth = SupabaseAuth.fromEnvironment();
            return authenticate(auth, 600, (redirect, codeChallenge) -> {
                auth.requestRecovery(email, redirect, codeChallenge);
                onEmailSent.run();
            });
        });
    }

    private CompletableFuture<SupabaseAuth.Session> start(
            java.util.function.Supplier<SupabaseAuth.Session> operation) {
        if (started || result.isDone()) {
            return result;
        }

        started = true;

        CompletableFuture.runAsync(() -> {
            try {
                finish(operation.get(), null);

            } catch (RuntimeException error) {
                finish(null, error);
            }
        });

        return result;
    }

    public void cancel() {
        abort("Login cancelado. Você pode tentar novamente.");
    }

    public void expire() {
        abort("Tempo de login esgotado. Tente novamente.");
    }

    private synchronized void abort(String message) {

        if (result.isDone()) {
            return;
        }

        abortReason = new IllegalStateException(message);

        callback.completeExceptionally(abortReason);

        closeServer();

        result.completeExceptionally(abortReason);
    }

    private synchronized void finish(
            SupabaseAuth.Session session,
            RuntimeException error
    ) {

        closeServer();

        if (abortReason != null) {

            result.completeExceptionally(abortReason);

        } else if (error != null) {

            Throwable cause = error;

            while (cause instanceof CompletionException
                    && cause.getCause() != null) {

                cause = cause.getCause();
            }

            result.completeExceptionally(cause);

        } else {

            result.complete(session);
        }
    }

    SupabaseAuth.Session authenticate(
            SupabaseAuth auth,
            Browser browser
    ) {
        return authenticate(auth, TIMEOUT_SECONDS, (redirect, codeChallenge) -> {
            URI authorize = auth.project().resolve("/auth/v1/authorize?provider=google"
                    + "&redirect_to=" + URLEncoder.encode(redirect, StandardCharsets.UTF_8)
                    + "&code_challenge=" + codeChallenge + "&code_challenge_method=s256");
            browser.open(authorize);
        });
    }

    private SupabaseAuth.Session authenticate(SupabaseAuth auth, int seconds, FlowStart startFlow) {
        byte[] random = new byte[32];

        RANDOM.nextBytes(random);

        String verifier = base64Url(random);
        String code;

        try {

            openServer();

            callback.orTimeout(
                    seconds,
                    TimeUnit.SECONDS
            );

            ensureActive();

            startFlow.begin(CALLBACK_URL, challenge(verifier));

            code = callback.join();

        } catch (IOException error) {

            throw new IllegalStateException(
                    "Não foi possível iniciar a autenticação."
            );

        } catch (CompletionException error) {

            if (error.getCause() instanceof TimeoutException) {

                throw new IllegalStateException(
                        "Tempo de autenticação esgotado. Tente novamente."
                );
            }

            if (error.getCause() instanceof IllegalStateException cause) {
                throw cause;
            }

            throw error;

        } finally {

            closeServer();
        }

        ensureActive();

        var session = auth.exchangeCode(code, verifier);

        ensureActive();

        return session;
    }

    private synchronized void openServer() {

        ensureActive();

        try {

            server = HttpServer.create(
                    new InetSocketAddress(
                            "127.0.0.1",
                            CALLBACK_PORT
                    ),
                    0
            );

        } catch (IOException error) {

            throw new IllegalStateException(
                    "A porta de login 53682 está indisponível. "
                            + "Feche outra instância do Regor e tente novamente."
            );
        }

        server.createContext(
                CALLBACK_PATH,
                this::handleCallback
        );

        server.start();
    }

    private synchronized void closeServer() {

        if (server != null) {

            server.stop(0);
            server = null;
        }
    }

    private void ensureActive() {

        if (abortReason != null) {
            throw abortReason;
        }
    }

    private static void openBrowser(URI uri) throws IOException {

        if (!Desktop.isDesktopSupported()
                || !Desktop.getDesktop()
                .isSupported(Desktop.Action.BROWSE)) {

            throw new IllegalStateException(
                    "O navegador padrão não está disponível. "
                            + "Verifique a configuração do sistema."
            );
        }

        Desktop.getDesktop().browse(uri);
    }

    private void handleCallback(
            HttpExchange exchange
    ) throws IOException {

        try (exchange) {

            if (!"GET".equals(exchange.getRequestMethod())
                    || !CALLBACK_PATH.equals(
                    exchange.getRequestURI().getPath()
            )) {

                exchange.sendResponseHeaders(404, -1);
                return;
            }

            if (callback.isDone()) {

                exchange.sendResponseHeaders(410, -1);
                return;
            }

            String query =
                    exchange.getRequestURI().getRawQuery();

            String code = parameter(query, "code");
            String error = parameter(query, "error");
            String errorCode = parameter(query, "error_code");

            boolean failed =
                    !error.isBlank() || !errorCode.isBlank();

            if (code.isBlank() && !failed) {

                exchange.sendResponseHeaders(400, -1);
                return;
            }

            String message = failed
                    ? "Autenticação não autorizada. Volte ao Regor para tentar novamente."
                    : "Retorno recebido. Volte ao Regor para continuar.";

            byte[] response =
                    message.getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/plain; charset=UTF-8"
            );

            exchange.getResponseHeaders().set(
                    "Cache-Control",
                    "no-store"
            );

            exchange.getResponseHeaders().set(
                    "Referrer-Policy",
                    "no-referrer"
            );

            try {

                exchange.sendResponseHeaders(
                        200,
                        response.length
                );

                try (var body = exchange.getResponseBody()) {

                    body.write(response);
                }

            } finally {

                if (failed) {

                    String reason = !errorCode.isBlank()
                            ? errorCode
                            : error;

                    String suffix =
                            reason.matches("[a-zA-Z0-9_-]{1,80}")
                                    ? " (" + reason + ")"
                                    : "";

                    callback.completeExceptionally(
                            new IllegalStateException(
                                    "Autenticação não autorizada"
                                            + suffix + "."
                            )
                    );

                } else {

                    callback.complete(code);
                }
            }
        }
    }

    private static String parameter(
            String query,
            String name
    ) {

        if (query != null) {

            for (String part : query.split("&")) {

                if (part.startsWith(name + "=")) {

                    try {

                        return URLDecoder.decode(
                                part.substring(name.length() + 1),
                                StandardCharsets.UTF_8
                        );

                    } catch (IllegalArgumentException ignored) {

                        return "";
                    }
                }
            }
        }

        return "";
    }

    private static String challenge(String verifier) {

        try {

            return base64Url(
                    MessageDigest.getInstance("SHA-256")
                            .digest(
                                    verifier.getBytes(
                                            StandardCharsets.US_ASCII
                                    )
                            )
            );

        } catch (NoSuchAlgorithmException error) {

            throw new IllegalStateException(
                    "SHA-256 indisponível no Java."
            );
        }
    }

    private static String base64Url(byte[] value) {

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(value);
    }

    @FunctionalInterface
    interface Browser {

        void open(URI uri) throws IOException;
    }

    @FunctionalInterface
    private interface FlowStart {
        void begin(String redirect, String codeChallenge) throws IOException;
    }
}
