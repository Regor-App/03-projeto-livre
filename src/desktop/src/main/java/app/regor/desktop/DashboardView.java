package app.regor.desktop;

import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;

public final class DashboardView {
    private static final String SUN_ICON = "M10 2 V4 M10 16 V18 M2 10 H4 M16 10 H18 M4.3 4.3 L5.7 5.7 M14.3 14.3 L15.7 15.7 M4.3 15.7 L5.7 14.3 M14.3 5.7 L15.7 4.3 M14 10 A4 4 0 1 0 6 10 A4 4 0 1 0 14 10";
    private static final String MOON_ICON = "M15.5 12.8 A6.5 6.5 0 0 1 7.2 4.5 A6.5 6.5 0 1 0 15.5 12.8 Z";

    private final VBox content = new VBox(18);
    private final ToggleGroup navigation = new ToggleGroup();
    private final Label pageName = label("Início", "header-page");
    private SupabaseProfiles profiles;
    private SupabaseOnboarding onboarding;
    private SupabaseFriends friends;
    private SupabaseDiscovery discovery;
    private SupabaseNotifications notifications;
    private ToggleButton discoverPage, friendsPage, notificationsPage, messagesPage;
    private Button notificationButton;
    private Button themeButton;
    private long notificationGeneration;
    private ToggleButton home, profile, settings, help, activePage;
    private ProfileView currentProfile;
    private final Preferences preferences = Preferences.userNodeForPackage(DashboardView.class);
    private final Label account = label("", "header-account");
    private HBox accountChip;
    private BorderPane layout;
    private javafx.scene.image.ImageView brandMark;
    private SupabaseAuth.Session session;
    private Runnable onLogout;
    private boolean darkTheme;

    void show(Stage stage, SupabaseAuth.Session session, Runnable onLogout) {
        this.session = session;
        this.onLogout = onLogout;
        var auth = SupabaseAuth.fromEnvironment();
        profiles = new SupabaseProfiles(auth, session);
        onboarding = new SupabaseOnboarding(auth, session);
        friends = new SupabaseFriends(auth, session);
        discovery = new SupabaseDiscovery(auth, session);
        notifications = new SupabaseNotifications(auth, session);
        brandMark = RegorLogo.transparentMark(52, true);
        var wordmark = label("Regor", "dashboard-logo");
        var brand = new HBox(11, brandMark, wordmark);
        brand.setAccessibleText("Regor");
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("sidebar-brand");
        VBox sidebar = new VBox(4);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(224);
        sidebar.setMinWidth(198);

        home = nav("Início", "M2 9 L10 2 L18 9 V18 H12 V12 H8 V18 H2 Z", this::showHome);
        discoverPage = nav("Descobrir", "M8 2 A6 6 0 1 0 8 14 A6 6 0 1 0 8 2 M12.5 12.5 L18 18",
            () -> showContent(new DiscoverView(friends, discovery)));
        friendsPage = nav("Amigos", "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18 M14 3 Q20 6 14 9 M16 12 Q20 14 20 18",
            () -> showContent(new FriendsView(friends)));
        notificationsPage = nav("Notificações", "M3 15 H17 L15 12 V7 A5 5 0 0 0 5 7 V12 Z M8 18 H12",
            () -> showContent(new NotificationsView(notifications, this::refreshNotificationCount, () -> select(friendsPage))));
        messagesPage = nav("Mensagens", "M2 3 H18 V14 H9 L4 18 V14 H2 Z",
            () -> showContent(new MessagesView(new SupabaseMessages(auth, session), friends)));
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

        sidebar.getChildren().addAll(brand, label("NAVEGAÇÃO", "sidebar-section"), home,
            discoverPage, friendsPage, notificationsPage, messagesPage,
            nav("Comunidades", "M2 3 H8 V9 H2 Z M12 3 H18 V9 H12 Z M2 13 H8 V19 H2 Z M12 13 H18 V19 H12 Z",
                () -> showUnavailable("Comunidades")),
            label("CONTA", "sidebar-section"), profile,
            nav("Minhas fotos", "M2 3 H18 V17 H2 Z M5 14 L9 9 L12 12 L14 10 L18 15 M7 7 H7.2",
                () -> showScrollable(new PhotosView(discovery))),
            settings, help,
            spacer, logout, label("Versão " + AppVersion.current(), "sidebar-version"));

        account.setText(session.email());
        account.setWrapText(false);
        account.setMaxWidth(210);
        accountChip = new HBox(8, RegorUi.avatar(session.email(), 26), account);
        accountChip.setAlignment(Pos.CENTER_LEFT);
        accountChip.getStyleClass().add("header-account-chip");
        accountChip.managedProperty().bind(accountChip.visibleProperty());
        accountChip.setVisible(!preferences.getBoolean("hide-account-email", false));

        var headerSpace = new Region();
        HBox.setHgrow(headerSpace, Priority.ALWAYS);
        var sidebarToggle = new Button();
        sidebarToggle.getStyleClass().add("sidebar-toggle");
        sidebarToggle.setGraphic(icon("M2 3 H18 V17 H2 Z M7 3 V17 M10 7 H15 M10 10 H15 M10 13 H15"));

        themeButton = new Button();
        themeButton.getStyleClass().add("theme-toggle");
        themeButton.setOnAction(event -> {
            boolean nextTheme = !darkTheme;
            preferences.putBoolean("dark-dashboard", nextTheme);
            applyTheme(nextTheme);
            if (activePage == settings) showSettings();
        });

        notificationButton = new Button("Notificações");
        notificationButton.getStyleClass().addAll("secondary-button", "header-notification");
        notificationButton.setGraphic(icon("M3 15 H17 L15 12 V7 A5 5 0 0 0 5 7 V12 Z M8 18 H12"));
        notificationButton.setOnAction(event -> select(notificationsPage));

        var header = new HBox(10, sidebarToggle, pageName, headerSpace, themeButton, notificationButton, accountChip);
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

        var scene = new Scene(layout, 1260, 820);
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
            brandMark.setFitWidth(compact ? 40 : 52);
            brandMark.setFitHeight(compact ? 40 : 52);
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
        stage.setMinWidth(820);
        stage.setMinHeight(560);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (!canLeavePage()) event.consume();
        });
        stage.centerOnScreen();
        Platform.runLater(layout::requestFocus);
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
        notifications.unread().whenComplete((count, error) -> Platform.runLater(() -> {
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
        return RegorUi.icon(path);
    }

    private void select(ToggleButton button) {
        button.fire();
    }

    private void showHome() {
        var heading = label("Início", "page-title");
        var description = label("Seu perfil, suas amizades e suas preferências reunidos em um só lugar.", "page-lead");
        var kicker = label("REGOR", "hero-kicker");
        kicker.setWrapText(false);
        var edit = new Button("Editar meu perfil");
        edit.getStyleClass().add("hero-action");
        edit.setOnAction(event -> select(profile));
        var explore = new Button("Descobrir perfis");
        explore.getStyleClass().add("hero-ghost");
        explore.setOnAction(event -> select(discoverPage));
        var heroButtons = new FlowPane(10, 10, edit, explore);

        var identity = new VBox(12, kicker,
            label("Um espaço para suas conexões.", "hero-title"),
            label("Escolha o que compartilhar, converse com contatos autorizados e gerencie sua privacidade.", "hero-copy"),
            heroButtons);
        var emblemRing = new StackPane(RegorLogo.transparentMark(96, true));
        emblemRing.getStyleClass().add("hero-emblem-ring");
        emblemRing.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        var hero = new HBox(26, identity, emblemRing);
        HBox.setHgrow(identity, Priority.ALWAYS);
        hero.setAlignment(Pos.CENTER_LEFT);
        hero.getStyleClass().add("home-hero");

        var grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(16);
        for (int c = 0; c < 2; c++) {
            var col = new ColumnConstraints();
            col.setPercentWidth(50);
            col.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(col);
        }
        grid.add(homeCard("Descobrir", "Conheça pessoas com interesses em comum e envie solicitações.",
            "M8 2 A6 6 0 1 0 8 14 A6 6 0 1 0 8 2 M12.5 12.5 L18 18", () -> select(discoverPage)), 0, 0);
        grid.add(homeCard("Amigos", "Acompanhe suas conexões ativas, convites recebidos e bloqueios.",
            "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18", () -> select(friendsPage)), 1, 0);
        grid.add(homeCard("Mensagens", "Converse por texto com contatos conhecidos e aprovados.",
            "M2 3 H18 V14 H9 L4 18 V14 H2 Z", () -> select(messagesPage)), 0, 1);
        grid.add(homeCard("Configurações", "Personalize o tema claro ou escuro, atalhos e opções de conta.",
            "M2 5 H18 M2 10 H18 M2 15 H18 M6 3 V7 M14 8 V12 M8 13 V17", () -> select(settings)), 1, 1);

        var panel = new VBox(20, new VBox(4, heading, description), hero, label("Acesso rápido", "section-title"), grid);
        panel.setMaxWidth(1040);
        showScrollable(panel);
    }

    private VBox homeCard(String title, String description, String path, Runnable action) {
        var symbol = RegorUi.iconBox(path, 46);
        var spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        var open = new Button("Abrir");
        open.setGraphic(icon("M4 10 H15 M11 6 L15 10 L11 14"));
        open.setContentDisplay(ContentDisplay.RIGHT);
        open.getStyleClass().add("secondary-button");
        open.setOnAction(event -> action.run());
        var box = new VBox(11, symbol, label(title, "section-title"), label(description, "page-lead"), spacer, open);
        box.getStyleClass().addAll("profile-form", "home-card");
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private void showUnavailable(String name) {
        var symbol = RegorUi.iconBox("M2 3 H8 V9 H2 Z M12 3 H18 V9 H12 Z M2 13 H8 V19 H2 Z M12 13 H18 V19 H12 Z", 56);
        var pill = RegorUi.badge("EM BREVE", "pill-rose");
        var back = new Button("Voltar ao início");
        back.getStyleClass().add("profile-save");
        back.setOnAction(event -> select(home));
        var card = new VBox(14, new HBox(12, symbol, pill), label(name, "section-title"),
            label("Espaços temáticos moderados para grupos de estudo e projetos colaborativos estão em desenvolvimento para próximas versões do Regor.", "page-lead"),
            back);
        ((HBox) card.getChildren().getFirst()).setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("profile-form");
        var page = new VBox(18, new VBox(4, label(name, "page-title"),
            label("Recursos planejados para interação segura em grupo.", "page-lead")), card);
        page.setMaxWidth(960);
        showScrollable(page);
    }

    private void showSettings() {
        showScrollable(new SettingsView(session.email(), preferences,
            this::applyTheme, hidden -> accountChip.setVisible(!hidden),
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

    void applyTheme(boolean dark) {
        this.darkTheme = dark;
        if (brandMark != null) brandMark.setImage(RegorLogo.transparentMark(52, dark).getImage());
        if (themeButton != null) {
            themeButton.setGraphic(icon(dark ? SUN_ICON : MOON_ICON));
            String tip = dark ? "Alternar para tema claro" : "Alternar para tema escuro";
            themeButton.setAccessibleText(tip);
            themeButton.setTooltip(new Tooltip(tip));
        }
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
