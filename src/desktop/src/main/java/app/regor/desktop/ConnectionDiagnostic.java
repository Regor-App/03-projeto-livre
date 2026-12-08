package app.regor.desktop;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class ConnectionDiagnostic {
    enum State {
        NOT_CHECKED("Não verificado"),
        AVAILABLE("API respondeu HTTP 200"),
        UNAVAILABLE("API respondeu sem sucesso"),
        FAILED("Falha de comunicação");

        final String description;
        State(String description) { this.description = description; }
    }

    record Result(State state, long elapsedMs) {
        static Result notChecked() { return new Result(State.NOT_CHECKED, 0); }
        String description() {
            return state.description + (state == State.NOT_CHECKED ? "" : " (" + elapsedMs + " ms)");
        }
    }

    static CompletableFuture<Result> check(ApiClient api) {
        long start = System.nanoTime();
        return api.checkHealth().handle((healthy, error) -> {
            State state = error != null ? State.FAILED
                : Boolean.TRUE.equals(healthy) ? State.AVAILABLE : State.UNAVAILABLE;
            return new Result(state, Math.max(0, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)));
        });
    }

    static String report(Result result) {
        return "Regor " + AppVersion.current() + "\n"
            + "Java: " + Runtime.version().feature() + "\n"
            + "Sistema: " + System.getProperty("os.name") + "\n"
            + "Arquitetura: " + System.getProperty("os.arch") + "\n"
            + "Backend: " + result.description() + "\n"
            + "O teste não verifica autenticação ou banco de dados.";
    }
}
