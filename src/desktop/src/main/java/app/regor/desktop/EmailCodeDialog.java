package app.regor.desktop;

import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.concurrent.CompletableFuture;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;
import javafx.util.Duration;

/** Verifies a short-lived email code on Supabase; never stores it or a recovery session locally. */
final class EmailCodeDialog {
    private final Dialog<SupabaseAuth.Session> dialog = new Dialog<>();
    private final TextField code = new TextField();
    private final Label status = new Label();
    private final Button resend = new Button("Reenviar código");
    private final Button verify;
    private final PauseTransition cooldown = new PauseTransition(Duration.seconds(60));
    private final String email;
    private final boolean recovery;
    private final Consumer<SupabaseAuth.Session> success;
    private Function<String, CompletableFuture<SupabaseAuth.Session>> verifier;
    private SupabaseAuth.Session verifiedSession;
    private boolean busy;
    private boolean cooling;
    private Runnable closed = () -> {};
    private final ApiClient api;

    EmailCodeDialog(Window owner, String email, boolean alreadySent, boolean recovery,
                    Consumer<SupabaseAuth.Session> success, ApiClient api) {
    	this.api = api;
        this.email = email;
        this.recovery = recovery;
        this.success = success;
        this.verifier = value -> api.verifyEmailCode(email, value, recovery);
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        RegorDialogs.style(dialog, owner);
        dialog.setTitle(recovery ? "Verificar recuperação" : "Confirmar e-mail");
        var heading = new Label("Confirme seu e-mail");
        heading.getStyleClass().add("section-title");
        var description = new Label("Digite o código de verificação recebido em " + email + ".");
        description.setWrapText(true);
        var label = new Label("Código de verificação");
        label.setLabelFor(code);
        code.setPromptText("Código de 6 a 8 dígitos");
        code.setStyle("-fx-font-size: 24px; -fx-alignment: center;");
        code.setAccessibleText("Código de verificação de seis a oito dígitos");
        code.setTextFormatter(new TextFormatter<String>(change ->
            AuthValidation.isPartialEmailCode(change.getControlNewText()) ? change : null));
        status.setWrapText(true);
        resend.getStyleClass().add("secondary-button");
        resend.setOnAction(e -> send());
        var fields = new VBox(12, heading, description, label, code, resend, status);
        fields.setPrefWidth(360);
        fields.setAlignment(Pos.CENTER_LEFT);
        dialog.getDialogPane().setContent(fields);
        var action = new ButtonType("Confirmar código", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(action, ButtonType.CANCEL);
        dialog.setResultConverter(button -> button == action ? verifiedSession : null);
        verify = (Button) dialog.getDialogPane().lookupButton(action);
        verify.addEventFilter(ActionEvent.ACTION, e -> { e.consume(); verify(); });
        code.textProperty().addListener((obs, old, value) -> controls());
        code.setOnAction(e -> verify());
        cooldown.setOnFinished(e -> { cooling = false; controls(); });
        dialog.setOnShown(e -> {
            if (alreadySent) {
                status.setText("Confira sua caixa de entrada e spam.");
                startCooldown();
            } else send();
            code.requestFocus();
        });
        dialog.setOnHidden(e -> {
            cooldown.stop();
            code.clear();
            var completed = verifiedSession;
            verifiedSession = null;
            verifier = null;
            // Deliver the authenticated result only after the modal has closed.
            Platform.runLater(() -> {
                try {
                    if (completed != null) success.accept(completed);
                } finally {
                    closed.run();
                }
            });
        });
        controls();
    }

    void show() { dialog.show(); }
    void close() { dialog.close(); }
    void onClosed(Runnable action) { closed = action; }
    void useVerifier(Function<String, CompletableFuture<SupabaseAuth.Session>> action) { verifier = action; }

    private void startCooldown() {
        cooling = true;
        cooldown.playFromStart();
        controls();
    }

    private void controls() {
        verify.setDisable(busy || !AuthValidation.isEmailCode(code.getText()));
        code.setDisable(busy);
        resend.setDisable(busy || cooling);
        resend.setText(cooling ? "Reenviar em até 60 s" : "Reenviar código");
    }

    private void send() {
        if (busy || cooling) return;
        busy = true;
        controls();
        status.setText("Solicitando código…");
        api.sendEmailCode(email, recovery).whenComplete((unused, error) -> Platform.runLater(() -> {
            if (!dialog.isShowing()) return;
            busy = false;
            startCooldown();
            status.setText(error == null ? "Se a solicitação for válida, o código chegará por e-mail."
                : message(error));
        }));
    }

    private void verify() {
        if (busy || !AuthValidation.isEmailCode(code.getText())) return;
        busy = true;
        controls();
        status.setText("Verificando código…");
        verifier.apply(code.getText()).whenComplete((session, error) -> Platform.runLater(() -> {
            if (!dialog.isShowing()) return;
            busy = false;
            if (error != null || session == null) {
                status.setText(error == null ? "Não foi possível confirmar o código." : message(error));
                code.clear();
                controls();
                return;
            }
            verifiedSession = session;
            status.setText("Código confirmado. Continuando…");
            // A non-null result makes closing explicit, rather than treating
            // programmatic closure as cancellation of a Void dialog.
            dialog.setResult(session);
            if (dialog.isShowing()) dialog.close();
        }));
    }

    private static String message(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
        return error instanceof IllegalStateException ? error.getMessage() : "Não foi possível concluir a solicitação.";
    }
}
