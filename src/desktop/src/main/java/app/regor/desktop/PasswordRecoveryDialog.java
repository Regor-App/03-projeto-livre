package app.regor.desktop;

import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.stage.Modality;

final class PasswordRecoveryDialog {
    private final Dialog<Void> dialog = new Dialog<>();
    private final TextField email = new TextField();
    private final Label status = new Label();
    private final PasswordField password = new PasswordField();
    private final PasswordField confirmation = new PasswordField();
    private final VBox fields = new VBox(10);
    private final Button submit;
    private final Runnable onPasswordChanged;
    private EmailCodeDialog attempt;
    private SupabaseAuth.Session session;
    private boolean saving;
    private final boolean fixedEmail;
    private final ApiClient api;

    PasswordRecoveryDialog(Window owner, String address, Runnable onPasswordChanged, ApiClient api) {
        this(owner, address, false, onPasswordChanged, api);
    }

    PasswordRecoveryDialog(Window owner, String address, boolean fixedEmail, Runnable onPasswordChanged, ApiClient api) {
        this.onPasswordChanged = onPasswordChanged;
        this.api = api;
        this.fixedEmail = fixedEmail;
        dialog.initOwner(owner);
        RegorDialogs.style(dialog, owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(fixedEmail ? "Alterar senha" : "Recuperar senha");
        email.setText(address);
        email.setEditable(!fixedEmail);
        status.setWrapText(true);
        fields.setPrefWidth(370);
        var instructions = new Label("Por segurança, confirme o acesso ao e-mail antes de definir uma nova senha.");
        instructions.setWrapText(true);
        fields.getChildren().addAll(instructions, label("E-mail cadastrado", email), email, status);
        dialog.getDialogPane().setContent(fields);
        var submitType = new ButtonType("Enviar código", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(submitType, ButtonType.CANCEL);
        submit = (Button) dialog.getDialogPane().lookupButton(submitType);
        submit.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            if (session == null) {
                requestCode();
            } else {
                savePassword();
            }
        });
        dialog.setOnCloseRequest(event -> {
            if (saving) event.consume();
        });
        dialog.setOnHidden(event -> {
            if (attempt != null) attempt.close();
            session = null;
            password.clear();
            confirmation.clear();
        });
    }

    void show() {
        dialog.show();
    }

    void close() {
        dialog.close();
    }

    private void requestCode() {
        String address = email.getText().strip();
        if (!AuthValidation.isEmail(address)) {
            status.setText("Informe o e-mail cadastrado.");
            return;
        }
        submit.setDisable(true);
        email.setDisable(true);
        attempt = new EmailCodeDialog(dialog.getDialogPane().getScene().getWindow(), address, false, true, authenticated -> {
            if (!dialog.isShowing()) return;
            session = authenticated;
            submit.setDisable(false);
            submit.setText("Salvar nova senha");
            status.setText("Use pelo menos 8 caracteres.");
            fields.getChildren().setAll(label("Nova senha", password), password,
                label("Repita a nova senha", confirmation), confirmation, status);
            password.requestFocus();
        }, api);
        attempt.onClosed(() -> {
            attempt = null;
            if (session == null && dialog.isShowing()) {
                submit.setDisable(false);
                email.setDisable(false);
                status.setText("Solicite um novo código para continuar.");
            }
        });
        attempt.show();
    }

    private void savePassword() {
        String value = password.getText();
        if (!AuthValidation.isNewPassword(value) || !value.equals(confirmation.getText())) {
            status.setText("Use pelo menos 8 caracteres e repita a mesma senha.");
            return;
        }
        saving = true;
        submit.setDisable(true);
        password.clear();
        confirmation.clear();
        status.setText("Salvando nova senha…");
        api.updatePassword(session.accessToken(), value).whenComplete((unused, error) -> Platform.runLater(() -> {
            saving = false;
            if (!dialog.isShowing()) return;
            if (error == null) {
                dialog.close();
                onPasswordChanged.run();
            } else {
                status.setText(message(error));
                submit.setDisable(false);
            }
        }));
    }

    private static Label label(String text, TextField field) {
        var label = new Label(text);
        label.setLabelFor(field);
        return label;
    }

    private static String message(Throwable error) {
        Throwable cause = error instanceof CompletionException ? error.getCause() : error;
        return cause instanceof IllegalStateException
            ? cause.getMessage() : "Não foi possível recuperar a senha.";
    }
}
