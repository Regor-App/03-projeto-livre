package app.regor.desktop;

import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

final class AuthView extends BorderPane {
    private final ApiClient api;
    private final Consumer<SupabaseAuth.Session> onLogin;
    private final Image logo = new Image(getClass().getResourceAsStream("/images/regor-logo.jpeg"));
    private final Label title = label("", "auth-title");
    private final Label lead = label("", "auth-lead");
    private final Label status = label("", "auth-status");
    private final Label passwordHint = label("Use pelo menos 8 caracteres.", "auth-hint");
    private final TextField name = new TextField();
    private final TextField email = new TextField();
    private final PasswordField password = new PasswordField();
    private final ToggleButton loginTab = new ToggleButton("Entrar");
    private final ToggleButton registerTab = new ToggleButton("Criar conta");
    private final Button submit = new Button();
    private final Button google = new Button("Entrar com Google");
    private final VBox nameField = field("Nome de exibição", name);
    private final VBox fields = new VBox(15, nameField, field("E-mail", email), field("Senha", password), passwordHint);

    private boolean registering;
    private boolean disposed;
    private GoogleSignIn googleAttempt;
    private Timeline countdown;

    AuthView(ApiClient api, Consumer<SupabaseAuth.Session> onLogin) {
        this.api = api;
        this.onLogin = onLogin;
        getStyleClass().add("auth-root");

        var tabs = new ToggleGroup();
        loginTab.setToggleGroup(tabs);
        registerTab.setToggleGroup(tabs);
        var navigation = new HBox(4, loginTab, registerTab);
        navigation.getStyleClass().add("auth-tabs");
        for (var tab : new ToggleButton[] { loginTab, registerTab }) {
            tab.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(tab, Priority.ALWAYS);
        }
        loginTab.setOnAction(event -> selectMode(false));
        registerTab.setOnAction(event -> selectMode(true));

        name.setPromptText("Seu nome");
        email.setPromptText("nome@exemplo.com");
        password.setPromptText("Sua senha");
        submit.getStyleClass().add("auth-primary");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(event -> submitForm());
        google.getStyleClass().add("auth-google");
        google.setMaxWidth(Double.MAX_VALUE);
        google.setOnAction(event -> googleLogin());

        var divider = new HBox(12, new Separator(), label("ou", "auth-hint"), new Separator());
        divider.setAlignment(Pos.CENTER);
        HBox.setHgrow(divider.getChildren().getFirst(), Priority.ALWAYS);
        HBox.setHgrow(divider.getChildren().getLast(), Priority.ALWAYS);

        var compactIdentity = new HBox(10, logoView(44), label("Regor", "auth-compact-brand"));
        compactIdentity.setAlignment(Pos.CENTER_LEFT);
        compactIdentity.getStyleClass().add("auth-compact");
        compactIdentity.visibleProperty().bind(widthProperty().lessThan(780));
        compactIdentity.managedProperty().bind(compactIdentity.visibleProperty());

        var heading = new VBox(5, title, lead);
        var signIn = new VBox(16, compactIdentity, navigation, heading, fields, submit, divider, google, status,
            connectionStatus());
        signIn.getStyleClass().add("auth-form");
        signIn.setMaxWidth(440);
        signIn.setMaxHeight(Region.USE_PREF_SIZE);
        lead.setWrapText(true);
        lead.managedProperty().bind(lead.visibleProperty());
        status.setWrapText(true);
        status.setMaxWidth(Double.MAX_VALUE);
        status.managedProperty().bind(status.visibleProperty());
        status.visibleProperty().bind(status.textProperty().isNotEmpty());
        nameField.managedProperty().bind(nameField.visibleProperty());
        passwordHint.managedProperty().bind(passwordHint.visibleProperty());

        var canvas = new StackPane(signIn);
        var scroll = new ScrollPane(canvas);
        scroll.getStyleClass().add("auth-scroll");
        scroll.setFitToWidth(true);
        canvas.minHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
            () -> scroll.getViewportBounds().getHeight(), scroll.viewportBoundsProperty()));
        setCenter(scroll);

        var brand = brandPanel();
        brand.visibleProperty().bind(compactIdentity.visibleProperty().not());
        brand.managedProperty().bind(brand.visibleProperty());
        setLeft(brand);
        selectMode(false);
        Platform.runLater(email::requestFocus);
    }

    private StackPane brandPanel() {
        var frame = new StackPane(logoView(160));
        frame.getStyleClass().add("auth-logo-frame");
        frame.setMaxSize(174, 166);
        frame.setPrefSize(174, 166);
        var tagline = label("Conexões, amizades\ne comunidades.", "auth-tagline");
        var identity = new VBox(20, frame, new VBox(8, label("Regor", "auth-brand-name"), tagline));
        identity.setAlignment(Pos.CENTER_LEFT);
        identity.getStyleClass().add("auth-identity");

        var outer = new Circle(250);
        var inner = new Circle(190);
        for (var ring : new Circle[] { outer, inner }) {
            ring.getStyleClass().add("auth-ring");
            ring.setManaged(false);
            ring.setMouseTransparent(true);
        }
        var panel = new StackPane(outer, inner, identity);
        panel.setPrefWidth(398);
        panel.getStyleClass().add("auth-brand");
        for (var ring : new Circle[] { outer, inner }) {
            ring.centerXProperty().bind(panel.widthProperty().multiply(0.99));
            ring.centerYProperty().bind(panel.heightProperty().multiply(0.82));
        }
        var clip = new Rectangle();
        clip.widthProperty().bind(panel.widthProperty());
        clip.heightProperty().bind(panel.heightProperty());
        panel.setClip(clip);
        return panel;
    }

    private ImageView logoView(double size) {
        var view = new ImageView(logo);
        view.setViewport(new Rectangle2D(
            logo.getWidth() * 0.18, logo.getHeight() * 0.12,
            logo.getWidth() * 0.64, logo.getHeight() * 0.76));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    private HBox connectionStatus() {
        var check = new Button("Verificar conexão");
        check.getStyleClass().add("auth-check");
        var result = label("", "auth-hint");
        result.setWrapText(true);
        check.setOnAction(event -> {
            check.setDisable(true);
            result.setText("Verificando…");
            api.checkHealth().whenComplete((online, error) -> Platform.runLater(() -> {
                check.setDisable(false);
                result.setText(error == null && Boolean.TRUE.equals(online)
                    ? "Servidor disponível." : "Servidor indisponível.");
            }));
        });
        var footer = new HBox(12, check, result);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getStyleClass().add("auth-footer");
        return footer;
    }

    private void selectMode(boolean registration) {
        registering = registration;
        (registration ? registerTab : loginTab).setSelected(true);
        title.setText(registration ? "Crie sua conta" : "Entrar no Regor");
        lead.setText("Cadastre-se com seu e-mail ou use sua conta Google.");
        lead.setVisible(registration);
        nameField.setVisible(registration);
        passwordHint.setVisible(registration);
        submit.setText(registration ? "Criar minha conta" : "Entrar com e-mail");
        password.clear();
        status.setText("");
    }

    private void submitForm() {
        String address = email.getText().strip();
        String secret = password.getText();
        String displayName = name.getText().strip();
        if (address.isEmpty() || secret.isEmpty()) {
            status.setText("Informe seu e-mail e sua senha.");
            return;
        }
        if (registering && (displayName.isEmpty() || secret.length() < 8)) {
            status.setText("Informe seu nome e uma senha de pelo menos 8 caracteres.");
            return;
        }
        setBusy(true, false);
        password.clear();
        if (registering) {
            submitRegistration(displayName, address, secret);
        } else {
            status.setText("Entrando…");
            SupabaseAuth.signInWithPassword(address, secret)
                .whenComplete((session, error) -> Platform.runLater(() -> finishLogin(session, error)));
        }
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
                selectMode(false);
                status.setText("Cadastro recebido. Confirme seu e-mail antes de entrar.");
                return;
            }
            status.setText(switch (code) {
                case 400, 422 -> "Confira o nome, o e-mail e a senha.";
                case 429 -> "Aguarde antes de tentar novamente.";
                case 503 -> "O cadastro ainda não está configurado no servidor.";
                default -> "Cadastro indisponível no momento.";
            });
        }));
    }

    private void googleLogin() {
        if (googleAttempt != null) {
            googleAttempt.cancel();
            return;
        }
        var attempt = new GoogleSignIn();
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
            google.setText("Entrar com Google");
            finishLogin(session, error);
        }));
    }

    private void finishLogin(SupabaseAuth.Session session, Throwable error) {
        if (disposed) {
            return;
        }
        if (error == null) {
            onLogin.accept(session);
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
        loginTab.setDisable(busy);
        registerTab.setDisable(busy);
        fields.setDisable(busy);
        submit.setDisable(busy);
        google.setDisable(busy && !canCancelGoogle);
    }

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
        password.clear();
    }

    private static VBox field(String text, TextField input) {
        var label = label(text, "auth-field-label");
        label.setLabelFor(input);
        return new VBox(6, label, input);
    }

    private static Label label(String text, String styleClass) {
        var label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }
}
