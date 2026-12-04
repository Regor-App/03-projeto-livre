package app.regor.desktop;

import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class RegorApplication extends Application {
    private SupabaseAuth.Session session;

    @Override
    public void start(Stage stage) {
        var api = ApiClient.fromEnvironment();
        var name = new Label("Regor");
        name.getStyleClass().add("brand");
        var subtitle = new Label("Conexões, amizades e comunidades.");
        subtitle.getStyleClass().add("subtitle");
        var status = new Label("Conexão ainda não verificada.");
        status.setWrapText(true);
        var check = new Button("Verificar conexão");
        check.setOnAction(event -> {
            check.setDisable(true);
            status.setText("Conectando ao servidor...");
            api.checkHealth().whenComplete((online, error) -> Platform.runLater(() -> {
                status.setText(error == null && Boolean.TRUE.equals(online)
                        ? "Servidor disponível." : "Servidor indisponível. Verifique a configuração e tente novamente.");
                check.setDisable(false);
            }));
        });
        var register = new Button("Criar conta");
        register.setOnAction(event -> openRegistration(stage, api));

        var emailLogin = new Button("Entrar com e-mail");
        var google = new Button("Entrar com Google");
        var loginStatus = new Label();
        loginStatus.setWrapText(true);
        loginStatus.setManaged(false);
        Consumer<SupabaseAuth.Session> onLogin = authenticated -> {
            session = authenticated;

            new DashboardView().show(
                    stage,
                    session.email(),
                    () -> {
                        session = null;
                        start(stage);
                    }
            );
        };
        emailLogin.setOnAction(event -> openEmailLogin(stage, onLogin));
        google.setOnAction(event -> {
            google.setDisable(true);
            emailLogin.setDisable(true);
            loginStatus.setManaged(true);
            loginStatus.setText("Conclua o login no navegador.");
            new GoogleSignIn().signIn().whenComplete((authenticated, error) -> Platform.runLater(() -> {
                if (error == null) {
                    onLogin.accept(authenticated);
                    return;
                }

                loginStatus.setText(loginError(error));
                google.setDisable(false);
                emailLogin.setDisable(false);
            }));
        });

        var root = new VBox(18, name, subtitle, register, emailLogin, google, loginStatus, check, status);
        root.setAlignment(Pos.CENTER);
        var scene = new Scene(root, 800, 500);
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        stage.setTitle("Regor");
        stage.setMinWidth(420);
        stage.setMinHeight(320);
        stage.setScene(scene);
        stage.show();
    }

    private void openEmailLogin(Stage owner, Consumer<SupabaseAuth.Session> onLogin) {
        var dialog = new Dialog<Void>();
        dialog.initOwner(owner);
        dialog.setTitle("Entrar com e-mail");

        var email = new TextField();
        var emailLabel = new Label("E-mail");
        emailLabel.setLabelFor(email);
        var password = new PasswordField();
        var passwordLabel = new Label("Senha");
        passwordLabel.setLabelFor(password);
        var message = new Label();
        message.setWrapText(true);
        var fields = new VBox(8, emailLabel, email, passwordLabel, password);
        var content = new VBox(12, fields, message);
        content.setPrefWidth(320);
        dialog.getDialogPane().setContent(content);

        var submitType = new ButtonType("Entrar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(submitType, ButtonType.CANCEL);
        var submit = dialog.getDialogPane().lookupButton(submitType);
        submit.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            String address = email.getText().strip();
            if (address.isEmpty() || password.getText().isEmpty()) {
                message.setText("Informe seu e-mail e sua senha.");
                return;
            }

            submit.setDisable(true);
            fields.setDisable(true);
            message.setText("Entrando…");
            var login = SupabaseAuth.signInWithPassword(address, password.getText());
            password.clear();
            login.whenComplete((authenticated, error) -> Platform.runLater(() -> {
                if (!dialog.isShowing()) {
                    return;
                }
                if (error == null) {
                    onLogin.accept(authenticated);
                    dialog.close();
                    return;
                }
                message.setText(loginError(error));
                submit.setDisable(false);
                fields.setDisable(false);
                password.requestFocus();
            }));
        });
        dialog.show();
    }

    private static String loginError(Throwable error) {
        Throwable cause = error instanceof CompletionException ? error.getCause() : error;
        return cause instanceof IllegalStateException
            ? cause.getMessage() : "Não foi possível entrar no Regor.";
    }

    private void openRegistration(Stage owner, ApiClient api) {
        var dialog = new Dialog<Void>();
        dialog.initOwner(owner);
        dialog.setTitle("Criar conta");

        var name = new TextField();
        name.setPromptText("Nome");
        var email = new TextField();
        email.setPromptText("E-mail");
        var password = new PasswordField();
        password.setPromptText("Senha (mínimo de 8 caracteres)");

        var message = new Label();
        message.setWrapText(true);
        var fields = new VBox(12, name, email, password);
        var content = new VBox(12, fields, message);
        content.setPrefWidth(320);
        dialog.getDialogPane().setContent(content);

        var submitType = new ButtonType("Cadastrar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(submitType, ButtonType.CANCEL);
        var submit = dialog.getDialogPane().lookupButton(submitType);

        submit.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();

            String displayName = name.getText().strip();
            String emailAddress = email.getText().strip();
            if (displayName.isEmpty() || emailAddress.isEmpty() || password.getLength() < 8) {
                message.setText("Informe seu nome, e-mail e uma senha de pelo menos 8 caracteres.");
                return;
            }

            submit.setDisable(true);
            fields.setDisable(true);
            message.setText("Enviando cadastro…");
            api.register(displayName, emailAddress, password.getText())
                    .whenComplete((status, error) -> Platform.runLater(() -> {
                        password.clear();

                        if (error != null) {
                            message.setText("Não foi possível conectar ao servidor.");
                        } else {
                            message.setText(switch (status) {
                                case 202 -> "Solicitação recebida. Confira seu e-mail.";
                                case 400 -> "Confira o nome, o e-mail e a senha.";
                                case 422 -> "O cadastro não foi aceito. Confira os dados.";
                                case 429 -> "Aguarde antes de tentar novamente.";
                                case 503 -> "O cadastro ainda não foi configurado no servidor.";
                                default -> "Cadastro indisponível no momento.";
                            });
                            if (status == 202) {
                                return;
                            }
                        }

                        fields.setDisable(false);
                        submit.setDisable(false);
                    }));
        });

        dialog.show();
    }
}
