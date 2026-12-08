package app.regor.desktop;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/** A consumed OTP may already have confirmed signup. Only a valid password
 * session can recover from a failed OTP exchange; never bypass Supabase auth. */
final class RegistrationSession {
    private RegistrationSession() {}

    static <T> CompletableFuture<T> complete(Supplier<CompletableFuture<T>> otp,
                                             Supplier<CompletableFuture<T>> password) {
        return otp.get().handle((session, error) -> {
            if (error == null && session != null) {
                return CompletableFuture.completedFuture(session);
            }
            Throwable original = error == null ? new IllegalStateException("Sessão não confirmada.") : error;
            return password.get().handle((fallback, fallbackError) -> {
                if (fallbackError == null && fallback != null) return fallback;
                throw new CompletionException(original);
            });
        }).thenCompose(next -> next);
    }
}
