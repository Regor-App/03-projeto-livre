package app.regor.desktop;

import java.util.prefs.Preferences;
import javafx.geometry.Pos;
import javafx.scene.control.Tooltip;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ButtonBase;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;

public final class DashboardView {
    private final VBox content = new VBox(18);
    private final ToggleGroup navigation = new ToggleGroup();
    private final Label pageName = label("Início", "header-page");
    private SupabaseProfiles profiles;
    private SupabaseOnboarding onboarding;
    private SupabaseFriends friends;
    private SupabaseDiscovery discovery;
    private SupabaseNotifications notifications;
    private ToggleButton friendsPage, notificationsPage;
    private Button notificationButton;
    private long notificationGeneration;
    private ToggleButton home, profile, settings, help, activePage;
    private ProfileView currentProfile;
    private final Preferences preferences = Preferences.userNodeForPackage(DashboardView.class);
    private final Label account = label("", "header-account");
    private BorderPane layout;
    private javafx.scene.image.ImageView brandMark;
    private SupabaseAuth.Session session;
    private Runnable onLogout;

    void show(Stage stage, SupabaseAuth.Session session, Runnable onLogout) {
        this.session = session;
        this.onLogout = onLogout;
        var auth = SupabaseAuth.fromEnvironment();
        profiles = new SupabaseProfiles(auth, session);
        onboarding = new SupabaseOnboarding(auth, session);
        friends = new SupabaseFriends(auth, session);
        discovery = new SupabaseDiscovery(auth, session);
        notifications = new SupabaseNotifications(auth, session);
        brandMark = RegorLogo.transparentMark(56, false);
        var wordmark = label("Regor", "dashboard-logo");
        var brand = new HBox(10, brandMark, wordmark);
        brand.setAccessibleText("Regor");
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("sidebar-brand");
        VBox sidebar = new VBox(8);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(224);
        sidebar.setMinWidth(198);

        home = nav("Início", "M2 9 L10 2 L18 9 V18 H12 V12 H8 V18 H2 Z", this::showHome);
        profile = nav("Meu perfil", "M10 10 A4 4 0 1 0 10 2 A4 4 0 1 0 10 10 M2 18 Q2 12 10 12 Q18 12 18 18", this::showProfile);
        settings = nav("Configurações", "M10 2 V5 M10 15 V18 M2 10 H5 M15 10 H18 M4 4 L6 6 M14 14 L16 16 M4 16 L6 14 M14 6 L16 4 M14 10 A4 4 0 1 0 6 10 A4 4 0 1 0 14 10", this::showSettings);
        help = nav("Ajuda", "M18 10 A8 8 0 1 1 2 10 A8 8 0 1 1 18 10 M7 7 Q7 4 10 4 Q15 4 13 8 L10 11 V12 M10 15 V16", this::showHelp);
        var spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        var logout = new Button("Sair da conta");
        logout.getStyleClass().add("logout-button");
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.setAlignment(Pos.CENTER_LEFT);
        logout.setGraphic(icon("M8 3 H3 V17 H8 M8 10 H19 M15 6 L19 10 L15 14"));
        logout.setAccessibleText("Sair da conta");
        logout.setTooltip(new Tooltip("Sair da conta"));
        logout.setOnAction(event -> confirmLogout());

        friendsPage = nav("Amigos", "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18 M14 3 Q20 6 14 9 M16 12 Q20 14 20 18",
            () -> showContent(new FriendsView(friends)));
        notificationsPage = nav("Notificações", "M3 15 H17 L15 12 V7 A5 5 0 0 0 5 7 V12 Z M8 18 H12",
            () -> showContent(new NotificationsView(notifications, this::refreshNotificationCount, () -> select(friendsPage))));
        sidebar.getChildren().addAll(brand, label("NAVEGAÇÃO", "sidebar-section"), home,
            nav("Descobrir", "M8 2 A6 6 0 1 0 8 14 A6 6 0 1 0 8 2 M12 12 L18 18",
                () -> showContent(new DiscoverView(friends, discovery))),
            friendsPage, notificationsPage,
            nav("Mensagens", "M2 3 H18 V14 H9 L4 18 V14 H2 Z", () -> showContent(new MessagesView(new SupabaseMessages(auth, session), friends))),
            nav("Comunidades", "M2 3 H8 V9 H2 Z M12 3 H18 V9 H12 Z M2 13 H8 V19 H2 Z M12 13 H18 V19 H12 Z",
                () -> showUnavailable("Comunidades")),
            label("CONTA", "sidebar-section"), profile,
            nav("Minhas fotos", "M2 3 H18 V17 H2 Z M5 14 L9 9 L12 12 L14 10 L18 15 M7 7 H7.2",
                () -> showScrollable(new PhotosView(discovery))),
            settings, help,
            spacer, logout, label("Versão " + AppVersion.current(), "sidebar-version"));

        account.setText(session.email());
        account.setWrapText(false);
        account.managedProperty().bind(account.visibleProperty());
        account.setVisible(!preferences.getBoolean("hide-account-email", false));
        account.setMaxWidth(220);
        var headerSpace = new Region();
        HBox.setHgrow(headerSpace, Priority.ALWAYS);
        var sidebarToggle = new Button();
        sidebarToggle.getStyleClass().add("sidebar-toggle");
        sidebarToggle.setGraphic(icon("M2 3 H18 V17 H2 Z M7 3 V17 M10 7 H15 M10 10 H15 M10 13 H15"));
        notificationButton = new Button("Notificações");
        notificationButton.getStyleClass().addAll("secondary-button", "header-notification");
        notificationButton.setGraphic(icon("M3 15 H17 L15 12 V7 A5 5 0 0 0 5 7 V12 Z M8 18 H12"));
        notificationButton.setOnAction(event -> select(notificationsPage));
        var header = new HBox(12, sidebarToggle, pageName, headerSpace, notificationButton, account);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dashboard-header");

        content.getStyleClass().add("dashboard-content");
        var center = new BorderPane(content);
        center.setTop(header);
        layout = new BorderPane(center);
        layout.getStyleClass().add("dashboard");
        var sidebarScroll = new ScrollPane(sidebar);
        sidebarScroll.getStyleClass().add("sidebar-scroll");
        sidebarScroll.setFitToWidth(true);
        sidebarScroll.setFitToHeight(true);
        sidebarScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sidebarScroll.setPrefWidth(224);
        sidebarScroll.setMinWidth(198);
        layout.setLeft(sidebarScroll);
        sidebarScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        applyTheme(preferences.getBoolean("dark-dashboard", true));
        select(home);

        var scene = new Scene(layout, 1240, 800);
        scene.getStylesheets().add(getClass().getResource("dashboard.css").toExternalForm());
        registerShortcut(scene, KeyCode.DIGIT1, home);
        registerShortcut(scene, KeyCode.DIGIT2, profile);
        registerShortcut(scene, KeyCode.DIGIT3, settings);
        registerShortcut(scene, KeyCode.DIGIT4, help);
        Runnable updateSidebar = () -> {
            boolean narrow = SidebarLayout.requiresCompact(scene.getWidth());
            boolean compact = SidebarLayout.isCompact(scene.getWidth(),
                preferences.getBoolean("compact-sidebar", false));
            double width = SidebarLayout.width(compact);
            sidebarScroll.setMinWidth(width);
            sidebarScroll.setPrefWidth(width);
            sidebarScroll.setMaxWidth(width);
            sidebar.setMinWidth(0);
            if (compact) {
                if (!sidebar.getStyleClass().contains("compact-sidebar"))
                    sidebar.getStyleClass().add("compact-sidebar");
            } else {
                sidebar.getStyleClass().remove("compact-sidebar");
            }
            brandMark.setFitWidth(compact ? 42 : 56);
            brandMark.setFitHeight(compact ? 42 : 56);
            wordmark.setVisible(!compact);
            wordmark.setManaged(!compact);
            brand.setAlignment(compact ? Pos.CENTER : Pos.CENTER_LEFT);
            for (var child : sidebar.getChildren()) {
                if (child instanceof ButtonBase button) {
                    button.setContentDisplay(compact ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
                    button.setAlignment(compact ? Pos.CENTER : Pos.CENTER_LEFT);
                } else if (child instanceof Label text) {
                    text.setVisible(!compact);
                    text.setManaged(!compact);
                }
            }
            String action = narrow ? "Menu compacto em janela estreita"
                : compact ? "Expandir menu lateral" : "Recolher menu lateral";
            sidebarToggle.setAccessibleText(action);
            sidebarToggle.setTooltip(new Tooltip(action));
            sidebarToggle.setDisable(narrow);
        };
        sidebarToggle.setOnAction(event -> {
            preferences.putBoolean("compact-sidebar", !preferences.getBoolean("compact-sidebar", false));
            updateSidebar.run();
        });
        scene.widthProperty().addListener((obs, old, width) -> updateSidebar.run());
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.B, KeyCombination.SHORTCUT_DOWN),
            sidebarToggle::fire);
        updateSidebar.run();
        stage.setTitle("Regor " + AppVersion.current());
        stage.setMinWidth(800);
        stage.setMinHeight(550);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (!canLeavePage()) event.consume();
        });
        stage.centerOnScreen();
        var poll = new javafx.animation.Timeline(new javafx.animation.KeyFrame(
            javafx.util.Duration.seconds(30), event -> refreshNotificationCount()));
        poll.setCycleCount(javafx.animation.Animation.INDEFINITE);
        stage.sceneProperty().addListener(new javafx.beans.value.ChangeListener<Scene>() {
            @Override public void changed(javafx.beans.value.ObservableValue<? extends Scene> observable,
                                          Scene previous, Scene next) {
                if (next != scene) {
                    poll.stop();
                    notificationGeneration++;
                    stage.sceneProperty().removeListener(this);
                }
            }
        });
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, event -> {
            poll.stop();
            notificationGeneration++;
        });
        refreshNotificationCount();
        poll.play();
    }

    private void refreshNotificationCount() {
        long generation = ++notificationGeneration;
        notifications.unread().whenComplete((count, error) -> javafx.application.Platform.runLater(() -> {
            if (generation != notificationGeneration) return;
            String value = error != null ? "Notificações · —" : count == 0 ? "Notificações"
                : "Notificações · " + (count > 99 ? "99+" : count);
            notificationButton.setText(value);
            notificationButton.setAccessibleText(error != null ? "Notificações: contagem indisponível"
                : "Notificações: " + count + " não lidas");
        }));
    }

    private void registerShortcut(Scene scene, KeyCode key, ToggleButton button) {
        var combination = new KeyCodeCombination(key, KeyCombination.SHORTCUT_DOWN);
        button.setTooltip(new Tooltip(button.getText() + " (" + combination.getDisplayText() + ")"));
        scene.getAccelerators().put(combination, () -> select(button));
    }

    private ToggleButton nav(String name, String path, Runnable action) {
        var button = new ToggleButton(name);
        button.setGraphic(icon(path));
        button.setTooltip(new Tooltip(name));
        button.setAccessibleText(name);
        button.getStyleClass().add("navigation-button");
        button.setToggleGroup(navigation);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setOnAction(event -> {
            if (activePage == button) {
                button.setSelected(true);
                return;
            }
            if (!canLeavePage()) {
                navigation.selectToggle(activePage);
                return;
            }
            currentProfile = null;
            activePage = button;
            button.setSelected(true);
            pageName.setText(name);
            action.run();
        });
        return button;
    }

    private static SVGPath icon(String path) {
        var icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("navigation-icon");
        icon.setMouseTransparent(true);
        return icon;
    }

    private void select(ToggleButton button) {
        button.fire();
    }

    private void showHome() {
        var heading = label("Início", "page-title");
        var description = label("Seu perfil, suas amizades e suas preferências.", "page-lead");
        var identity = new VBox(12, label("REGOR", "hero-kicker"),
            label("Um espaço para suas conexões.", "hero-title"),
            label("Escolha o que compartilhar e gerencie sua experiência.", "hero-copy"));
        var edit = new Button("Editar meu perfil");
        edit.getStyleClass().add("hero-action");
        edit.setOnAction(event -> select(profile));
        identity.getChildren().add(edit);
        var hero = new HBox(22, identity, RegorLogo.transparentMark(120, true));
        HBox.setHgrow(identity, Priority.ALWAYS);
        hero.setAlignment(Pos.CENTER_LEFT);
        hero.getStyleClass().add("home-hero");
        var cards = new FlowPane(14,14);
        cards.getChildren().addAll(
            homeCard("Amigos", "Gerencie amizades e solicitações.", "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18", () -> select(friendsPage)),
            homeCard("Notificações", "Consulte seus avisos.", "M3 15 H17 L15 12 V7 A5 5 0 0 0 5 7 V12 Z M8 18 H12", () -> select(notificationsPage)),
            homeCard("Configurações", "Controle aparência e privacidade.", "M2 5 H18 M2 10 H18 M2 15 H18 M6 3 V7 M14 8 V12 M8 13 V17", () -> select(settings)));
        var panel = new VBox(22, heading, description, hero, label("Acesso rápido", "section-title"), cards);
        panel.setMaxWidth(1000);
        showScrollable(panel);
    }

    private VBox homeCard(String title, String description, String path, Runnable action) {
        var symbol = new StackPane(icon(path));
        symbol.getStyleClass().add("home-symbol");
        symbol.setMaxSize(44,44);
        symbol.setMinSize(44,44);
        var open = new Button("Abrir  →");
        open.getStyleClass().add("secondary-button");
        open.setOnAction(event -> action.run());
        var box = new VBox(12, symbol, label(title, "section-title"), label(description, "page-lead"), open);
        box.getStyleClass().addAll("profile-form", "home-card");
        box.setPrefWidth(255);
        return box;
    }

    private void showUnavailable(String name) {
        var back = new Button("Voltar ao início");
        back.getStyleClass().add("profile-save");
        back.setOnAction(event -> select(home));
        var panel = new VBox(14, label(name, "page-title"),
            label("Esta área ainda está em desenvolvimento.", "page-lead"), back);
        panel.getStyleClass().add("profile-form");
        showScrollable(panel);
    }

    private void showSettings() {
        showScrollable(new SettingsView(session.email(), preferences,
            this::applyTheme, hidden -> account.setVisible(!hidden),
            () -> select(profile), this::changePassword, this::confirmLogout, () -> select(help)));
    }

    private void showHelp() {
        showScrollable(new SupportView(ApiClient.fromEnvironment()));
    }

    private void changePassword() {
        var dialog = new PasswordRecoveryDialog(content.getScene().getWindow(), session.email(), true, () -> {
            var owner = content.getScene().getWindow();
            onLogout.run();
            var notice = new Alert(Alert.AlertType.INFORMATION);
            notice.initOwner(owner);
            RegorDialogs.style(notice, owner);
            notice.setTitle("Senha atualizada");
            notice.setHeaderText("Entre novamente com sua nova senha.");
            notice.showAndWait();
        });
        dialog.show();
    }

    private void applyTheme(boolean dark) {
        if (brandMark != null) brandMark.setImage(RegorLogo.transparentMark(56, dark).getImage());
        if (dark && !layout.getStyleClass().contains("dark-dashboard")) {
            layout.getStyleClass().add("dark-dashboard");
        } else if (!dark) {
            layout.getStyleClass().remove("dark-dashboard");
        }
    }

    private boolean canLeavePage() {
        if (currentProfile == null) return true;
        if (currentProfile.isSaving()) {
            var dialog = new Alert(Alert.AlertType.INFORMATION);
            dialog.initOwner(content.getScene().getWindow());
            RegorDialogs.style(dialog, content.getScene().getWindow());
            dialog.setTitle("Salvando perfil");
            dialog.setHeaderText("O salvamento ainda está em andamento.");
            dialog.setContentText("Aguarde a confirmação antes de sair desta página.");
            dialog.showAndWait();
            return false;
        }
        if (!currentProfile.hasUnsavedChanges()) return true;
        var dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(content.getScene().getWindow());
        RegorDialogs.style(dialog, content.getScene().getWindow());
        dialog.setTitle("Alterações não salvas");
        dialog.setHeaderText("Descartar alterações no perfil?");
        dialog.setContentText("As alterações que ainda não foram salvas serão perdidas.");
        var discard = new ButtonType("Descartar", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        var stay = new ButtonType("Continuar editando", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getButtonTypes().setAll(discard, stay);
        return dialog.showAndWait().filter(discard::equals).isPresent();
    }

    private void confirmLogout() {
        if (!canLeavePage()) return;
        var dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(content.getScene().getWindow());
        RegorDialogs.style(dialog, content.getScene().getWindow());
        dialog.setTitle("Sair do Regor");
        dialog.setHeaderText("Encerrar a sessão neste aplicativo?");
        dialog.setContentText("Você precisará entrar novamente para acessar sua conta.");
        var leave = new ButtonType("Sair", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        var cancel = new ButtonType("Cancelar", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getButtonTypes().setAll(leave, cancel);
        if (dialog.showAndWait().filter(leave::equals).isPresent()) {
            onLogout.run();
        }
    }

    private void showProfile() {
        currentProfile = new ProfileView(profiles, onboarding);
        showScrollable(currentProfile);
    }

    private void showContent(javafx.scene.Node node) {
        if (node instanceof Region region) {
            VBox.setVgrow(region, Priority.ALWAYS);
        }
        content.getChildren().setAll(node);
    }

    private void showScrollable(javafx.scene.Node node) {
        var scroll = new ScrollPane(node);
        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        showContent(scroll);
    }

    private static Label label(String text, String style) {
        var label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }
}
