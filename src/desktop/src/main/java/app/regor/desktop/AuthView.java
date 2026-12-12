package app.regor.desktop;

import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.prefs.Preferences;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

final class AuthView extends BorderPane {
    private final ApiClient api;
    private final BiConsumer<SupabaseAuth.Session, Boolean> onLogin;
    private final Label title = label("", "auth-title");
    private final Label lead = label("", "auth-lead");
    private final Label status = label("", "auth-status");
    private final Label passwordHint = label("Use pelo menos 8 caracteres.", "auth-hint");
    private final TextField email = new TextField();
    private final PasswordField password = new PasswordField();
    private final TextField visiblePassword = new TextField();
    private final ToggleButton reveal = new ToggleButton();
    private final CheckBox remember = new CheckBox("Lembrar meu e-mail");
    private final CheckBox keepSession = new CheckBox("Manter conectado neste dispositivo");
    private final Hyperlink forgot = new Hyperlink("Esqueceu a senha?");
    private final HBox loginOptions = new HBox(12, remember, new Region(), forgot);
    private final Label modePrompt = label("", "auth-hint");
    private final Hyperlink modeLink = new Hyperlink();
    private static final javafx.css.PseudoClass REGISTRATION = javafx.css.PseudoClass.getPseudoClass("registration");
    private final Button submit = new Button();
    private final Button google = new Button("Entrar com Google");
    private final VBox fields = new VBox(12);
    private final Preferences preferences = Preferences.userNodeForPackage(AuthView.class);
    private static final String NETWORK_ICON =
            "M10 2 A8 8 0 1 0 10 18 A8 8 0 1 0 10 2 M2 10 H18 "
            + "M10 2 C12.8 4.5 12.8 15.5 10 18 C7.2 15.5 7.2 4.5 10 2";

    private final Button serverConfigButton = new Button();
    private Runnable verifyConnection = () -> {};
    private ServerAddressDialog serverDialog;

    private boolean registering;
    private boolean busy;
    private boolean disposed;
    private GoogleSignIn googleAttempt;
    private Timeline countdown;
    private PasswordRecoveryDialog recovery;
    private EmailCodeDialog emailConfirmation;
    private final Hyperlink confirmEmail = new Hyperlink("Confirmar meu e-mail");

    AuthView(ApiClient api, BiConsumer<SupabaseAuth.Session, Boolean> onLogin) {
        this.api = api;
        this.onLogin = onLogin;
        getStyleClass().addAll("auth-root", "auth-page");
        getStylesheets().add(getClass().getResource("auth-original.css").toExternalForm());
        modeLink.setOnAction(event -> selectMode(!registering));

        email.setPromptText("nome@exemplo.com");
        fields.getChildren().addAll(field("E-mail", email),
            passwordField(), passwordHint);
        String savedEmail = preferences.get("remembered-email", "");
        email.setText(savedEmail);
        remember.setSelected(!savedEmail.isEmpty());
        remember.setTooltip(new Tooltip("Guarda apenas o e-mail neste computador."));
        keepSession.setSelected(true);
        keepSession.setTooltip(new Tooltip("Use somente em um dispositivo pessoal. Desmarque em computadores compartilhados."));
        remember.setOnAction(event -> {
            if (!remember.isSelected()) {
                preferences.remove("remembered-email");
            }
        });
        loginOptions.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(loginOptions.getChildren().get(1), Priority.ALWAYS);
        forgot.setOnAction(event -> openRecovery());
        confirmEmail.setOnAction(event -> openConfirmation(email.getText().strip(), false));
        confirmEmail.visibleProperty().bind(loginOptions.visibleProperty());
        confirmEmail.managedProperty().bind(confirmEmail.visibleProperty());
        loginOptions.managedProperty().bind(loginOptions.visibleProperty());

        submit.getStyleClass().add("auth-primary");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(event -> submitForm());
        google.getStyleClass().add("auth-google");
        var googleMark = new ImageView(new Image(getClass().getResourceAsStream("/icons/google-g.png")));
        googleMark.setFitHeight(22);
        googleMark.setFitWidth(22);
        googleMark.setPreserveRatio(true);
        google.setGraphic(googleMark);
        google.setMaxWidth(Double.MAX_VALUE);
        google.setOnAction(event -> googleLogin());

        var divider = new HBox(14, new Separator(), label("ou", "auth-hint"), new Separator());
        divider.getStyleClass().add("auth-divider");
        divider.setAlignment(Pos.CENTER);
        HBox.setHgrow(divider.getChildren().getFirst(), Priority.ALWAYS);
        HBox.setHgrow(divider.getChildren().getLast(), Priority.ALWAYS);

        var heading = new VBox(5, title, lead);
        heading.setMaxWidth(Double.MAX_VALUE);
        var availability = connectionStatus();
        availability.visibleProperty().bind(loginOptions.visibleProperty());
        availability.managedProperty().bind(availability.visibleProperty());
        var confirmation = label("Você receberá um código para confirmar seu e-mail.", "auth-hint");
        confirmation.visibleProperty().bind(loginOptions.visibleProperty().not());
        confirmation.managedProperty().bind(confirmation.visibleProperty());
        var modeRow = new HBox(6, modePrompt, modeLink);
        modeRow.setAlignment(Pos.CENTER);
        var signIn = new VBox(12, heading, fields, loginOptions, keepSession, submit, status, divider, google,
            modeRow, confirmEmail, availability, confirmation);
        signIn.setAlignment(Pos.CENTER_LEFT);
        signIn.getStyleClass().add("auth-form");
        signIn.setMaxWidth(400);
        signIn.setMinWidth(0);
        signIn.setMaxHeight(Region.USE_PREF_SIZE);
        lead.setWrapText(true);
        title.setWrapText(true);
        lead.managedProperty().bind(lead.visibleProperty());
        status.setWrapText(true);
        status.setMaxWidth(Double.MAX_VALUE);
        status.managedProperty().bind(status.visibleProperty());
        status.visibleProperty().bind(status.textProperty().isNotEmpty());
        passwordHint.managedProperty().bind(passwordHint.visibleProperty());

        var logo = label("regor.", "auth-original-logo");
        var topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        configureServerButton();
        var topBar = new HBox(12, logo, topSpacer, serverConfigButton);
        topBar.setAlignment(Pos.CENTER_LEFT);
        
        var canvas = new StackPane(signIn);
        canvas.setAlignment(Pos.CENTER);
        VBox.setVgrow(canvas, Priority.ALWAYS);
        var column = new VBox(16, topBar, canvas);

        var scroll = new ScrollPane(column);
        scroll.getStyleClass().add("auth-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinWidth(0);
        scroll.setMaxWidth(Double.MAX_VALUE);
        column.minHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
            () -> scroll.getViewportBounds().getHeight(), scroll.viewportBoundsProperty()));
        HBox.setHgrow(scroll, Priority.ALWAYS);

        var brand = new Region();
        brand.getStyleClass().add("auth-brand");
        brand.setMinWidth(0);
        brand.setMaxHeight(Double.MAX_VALUE);
        var card = new HBox(scroll, brand);
        card.getStyleClass().add("auth-original-card");
        card.setMaxWidth(1200);
        brand.prefWidthProperty().bind(card.widthProperty().multiply(1 - 1 / 2.1));
        brand.visibleProperty().bind(widthProperty().greaterThanOrEqualTo(880));
        brand.managedProperty().bind(brand.visibleProperty());
        var clip = new Rectangle();
        clip.setArcWidth(56);
        clip.setArcHeight(56);
        clip.widthProperty().bind(card.widthProperty());
        clip.heightProperty().bind(card.heightProperty());
        card.setClip(clip);
        var shadow = new StackPane(card);
        shadow.getStyleClass().add("auth-original-shadow");
        shadow.setMaxWidth(1200);
        setCenter(new StackPane(shadow));
        widthProperty().addListener((observable, previous, width) ->
            pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("compact"), width.doubleValue() < 880));

        selectMode(false);
        Platform.runLater(email::requestFocus);
    }

    private HBox connectionStatus() {
        var signal = new javafx.scene.shape.Circle(4, Color.web("#9c796f"));
        var check = new Button("Verificar conexão");
        check.setGraphic(signal);
        check.getStyleClass().add("auth-check");
        Runnable verify = () -> {
            check.setDisable(true);
            check.setText("Verificando conexão…");
            api.checkHealth().orTimeout(6, TimeUnit.SECONDS).whenComplete((online, error) -> Platform.runLater(() -> {
                check.setDisable(false);
                boolean available = error == null && Boolean.TRUE.equals(online);
                signal.setFill(Color.web(available ? "#2f9a48" : "#aa292a"));
                check.setText(available ? "Servidor disponível" : "Servidor indisponível · tentar novamente");
            }));
        };
        check.setOnAction(event -> verify.run());
        verifyConnection = verify;
        verify.run();
        var footer = new HBox(12, check);
        footer.setAlignment(Pos.CENTER);
        footer.getStyleClass().add("auth-footer");
        return footer;
    }

    private void selectMode(boolean registration) {
        registering = registration;
        pseudoClassStateChanged(REGISTRATION, registration);
        title.setText(registration ? "Crie sua conta" : "Entrar");
        lead.setText(registration ? "Preencha seus dados para começar." : "Que bom ver você de novo.");
        modePrompt.setText(registration ? "Já tem conta?" : "Ainda não tem conta?");
        modeLink.setText(registration ? "Entrar" : "Cadastre-se");
        passwordHint.setVisible(registration);
        loginOptions.setVisible(!registration);
        submit.setText(registration ? "Criar minha conta" : "Entrar");
        google.setText(registration ? "Continuar com Google" : "Entrar com Google");
        String prompt = registration ? "Crie uma senha segura" : "Sua senha";
        password.setPromptText(prompt);
        visiblePassword.setPromptText(prompt);
        reveal.setSelected(false);
        password.clear();
        status.setText("");
    }

    private void submitForm() {
        if (busy || disposed) return;
        String address = email.getText().strip();
        String secret = password.getText();
        if (!AuthValidation.isEmail(address)) {
            status.setText("Informe um e-mail válido.");
            email.requestFocus();
            return;
        }
        if (secret.isEmpty()) {
            status.setText("Informe sua senha.");
            (reveal.isSelected() ? visiblePassword : password).requestFocus();
            return;
        }
        if (registering && !AuthValidation.isNewPassword(secret)) {
            status.setText("Escolha uma senha com pelo menos 8 caracteres.");
            (reveal.isSelected() ? visiblePassword : password).requestFocus();
            return;
        }
        setBusy(true, false);
        reveal.setSelected(false);
        password.clear();
        if (registering) {
            submitRegistration("Novo usuário", address, secret);
        } else {
            status.setText("Entrando…");
            api.login(address, secret)
            .whenComplete((session, error) -> Platform.runLater(() -> finishLogin(session, error)));
        }
    }

    private void openRecovery() {
        if (busy || disposed) return;
        recovery = new PasswordRecoveryDialog(getScene().getWindow(), email.getText().strip(), () ->
        	status.setText("Senha atualizada. Entre novamente com seu e-mail."), api);       
        recovery.show();
    }

    private void submitRegistration(String displayName, String address, String secret) {
        status.setText("Enviando cadastro…");
        api.register(displayName, address, secret).whenComplete((code, error) -> Platform.runLater(() -> {
            if (disposed) {
                return;
            }
            setBusy(false, false);
            if (error != null) {
                status.setText("Não foi possível conectar ao servidor.");
                return;
            }
            if (code == 202) {
                setBusy(true, false);
                status.setText("Verificando o próximo passo…");
                api.login(address, secret)
                    .whenComplete((session, loginError) -> Platform.runLater(() -> {
                        if (disposed) return;
                        setBusy(false, false);
                        selectMode(false);
                        if (loginError == null && session != null) {
                            var notice = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                            var owner = getScene().getWindow();
                            notice.initOwner(owner);
                            RegorDialogs.style(notice, owner);
                            notice.setTitle("Conta confirmada");
                            notice.setHeaderText("Este e-mail já possui uma conta confirmada.");
                            notice.setContentText("Você será direcionado à sua conta no Regor.");
                            notice.showAndWait();
                            finishLogin(session, null);
                        } else {
                            status.setText("Confira seu e-mail para concluir o cadastro.");
                            openConfirmation(address, true, secret);
                        }
                    }));
                return;
            }
            status.setText(switch (code) {
                case 400, 422 -> "Não foi possível criar a conta. Confira os dados. Se já possui uma conta, entre ou recupere a senha.";
                case 429 -> "Aguarde antes de tentar novamente.";
                case 503 -> "O cadastro ainda não está configurado no servidor.";
                default -> "Cadastro indisponível no momento.";
            });
        }));
    }

    private void openConfirmation(String address, boolean alreadySent) {
        openConfirmation(address, alreadySent, null);
    }

    private void openConfirmation(String address, boolean alreadySent, String registrationPassword) {
        if (busy || disposed) return;
        if (!AuthValidation.isEmail(address)) {
            status.setText("Informe o e-mail cadastrado.");
            email.requestFocus();
            return;
        }
        emailConfirmation = new EmailCodeDialog(getScene().getWindow(), address, alreadySent, false, session -> {}, api);
        if (registrationPassword != null) {
            emailConfirmation.useVerifier(value -> RegistrationSession.complete(
                () -> api.verifyEmailCode(address, value, false),
                () -> api.login(address, registrationPassword)));
        }
        emailConfirmation.onClosed(() -> {
            emailConfirmation = null;
            if (!disposed && !busy && !status.getText().startsWith("Não foi possível abrir")) {
                status.setText("Se já confirmou o e-mail, entre normalmente. Se necessário, solicite outro código.");
            }
        });
        emailConfirmation.show();
    }

    private void googleLogin() {
        if (googleAttempt != null) {
            googleAttempt.cancel();
            return;
        }
        if (busy || disposed) return;
        var attempt = new GoogleSignIn(api);
        googleAttempt = attempt;
        setBusy(true, true);
        google.setText("Cancelar login com Google");
        password.clear();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(GoogleSignIn.TIMEOUT_SECONDS);
        status.setText("Conclua o login no navegador.");
        countdown = new Timeline(new KeyFrame(Duration.seconds(1), tick -> {
            long remaining = Math.max(0, Math.ceilDiv(deadline - System.nanoTime(), 1_000_000_000L));
            status.setText(remaining == 0 ? "Confirmando a sessão…"
                : "Conclua no navegador. Tempo restante: " + remaining + " s.");
        }));
        countdown.setCycleCount(Timeline.INDEFINITE);
        countdown.play();
        attempt.signIn().whenComplete((session, error) -> Platform.runLater(() -> {
            if (googleAttempt != attempt) {
                return;
            }
            googleAttempt = null;
            countdown.stop();
            google.setText(registering ? "Continuar com Google" : "Entrar com Google");
            finishLogin(session, error);
        }));
    }

    private void finishLogin(SupabaseAuth.Session session, Throwable error) {
        if (disposed) {
            return;
        }
        if (error == null && session != null) {
            if (remember.isSelected()) {
                preferences.put("remembered-email", session.email());
            } else {
                preferences.remove("remembered-email");
            }
            password.clear();
            try {
                onLogin.accept(session, keepSession.isSelected());
            } catch (RuntimeException errorOpeningDashboard) {
                setBusy(false, false);
                status.setText("Não foi possível abrir o painel. Tente entrar novamente.");
            }
            return;
        }
        setBusy(false, false);
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        status.setText(cause instanceof IllegalStateException
            ? cause.getMessage() : "Não foi possível entrar no Regor.");
    }

    private void setBusy(boolean busy, boolean canCancelGoogle) {
        this.busy = busy;
        modeLink.setDisable(busy);
        fields.setDisable(busy);
        submit.setDisable(busy);
        submit.setText(busy ? (registering ? "Criando conta…" : "Entrando…") : (registering ? "Criar minha conta" : "Entrar"));
        forgot.setDisable(busy);
        confirmEmail.setDisable(busy);
        remember.setDisable(busy);
        keepSession.setDisable(busy);
        google.setDisable(busy && !canCancelGoogle);
        serverConfigButton.setDisable(busy);
    }

    void notice(String message) { status.setText(message); }

    void dispose() {
        disposed = true;
        if (countdown != null) {
            countdown.stop();
        }
        if (googleAttempt != null) {
            var attempt = googleAttempt;
            googleAttempt = null;
            attempt.cancel();
        }
        if (emailConfirmation != null) emailConfirmation.close();
        if (recovery != null) {
            recovery.close();
        }
        if (serverDialog != null) {
        	serverDialog.close();
        }
        password.clear();
    }

    private VBox passwordField() {
        password.textProperty().bindBidirectional(visiblePassword.textProperty());
        password.visibleProperty().bind(reveal.selectedProperty().not());
        password.managedProperty().bind(password.visibleProperty());
        visiblePassword.visibleProperty().bind(reveal.selectedProperty());
        visiblePassword.managedProperty().bind(visiblePassword.visibleProperty());
        reveal.setGraphic(icon("M1 8 Q9 -2 17 8 Q9 18 1 8 Z M12 8 A3 3 0 1 1 6 8 A3 3 0 1 1 12 8", "auth-field-icon"));
        reveal.setAccessibleText("Mostrar senha");
        reveal.selectedProperty().addListener((observable, previous, showing) ->
            reveal.setAccessibleText(showing ? "Ocultar senha" : "Mostrar senha"));
        reveal.getStyleClass().add("auth-reveal");
        StackPane.setAlignment(reveal, Pos.CENTER_RIGHT);
        var input = new StackPane(password, visiblePassword, reveal);
        input.getStyleClass().add("auth-password");
        var label = label("Senha", "auth-field-label");
        label.setLabelFor(password);
        return new VBox(5, label, input);
    }

    private static VBox field(String text, TextField input) {
        var label = label(text, "auth-field-label");
        label.setLabelFor(input);
        return new VBox(6, label, input);
    }

    private static SVGPath icon(String path, String styleClass) {
        var icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add(styleClass);
        icon.setMouseTransparent(true);
        if (styleClass.equals("auth-field-icon")) {
            StackPane.setMargin(icon, new javafx.geometry.Insets(0, 0, 0, 15));
        }
        return icon;
    }

    private static Label label(String text, String styleClass) {
        var label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }
    
    private void configureServerButton() {
        var glyph = new SVGPath();
        glyph.setContent(NETWORK_ICON);
        glyph.setFill(Color.TRANSPARENT);
        glyph.setStroke(Color.web("#9c796f"));
        glyph.setStrokeWidth(1.6);
        glyph.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        glyph.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        glyph.setMouseTransparent(true);

        serverConfigButton.setGraphic(glyph);
        serverConfigButton.getStyleClass().add("auth-check");
        serverConfigButton.setAccessibleText("Configurar endereço do servidor");
        updateServerTooltip();
        serverConfigButton.setOnAction(event -> openServerDialog());
    }

    private void updateServerTooltip() {
        serverConfigButton.setTooltip(new Tooltip("Servidor: " + api.baseUrl() + " (clique para alterar)"));
    }

    private void openServerDialog() {
        if (busy || disposed) return;
        serverDialog = new ServerAddressDialog(getScene().getWindow(), api, savedUrl -> {
            serverDialog = null;
            updateServerTooltip();
            status.setText("");
            verifyConnection.run();
        });
        serverDialog.show();
    }
}
