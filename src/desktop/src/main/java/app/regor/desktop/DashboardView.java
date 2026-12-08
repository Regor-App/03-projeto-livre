package app.regor.desktop;

import javafx.geometry.Pos;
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
    private ToggleButton home, profile;

    void show(Stage stage, SupabaseAuth.Session session, Runnable onLogout) {
        profiles = new SupabaseProfiles(SupabaseAuth.fromEnvironment(), session);
        var brand = new HBox(10, RegorLogo.dark(32), label("Regor", "dashboard-logo"));
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("sidebar-brand");
        VBox sidebar = new VBox(8);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(224);
        sidebar.setMinWidth(198);

        home = nav("Início", "M2 9 L10 2 L18 9 V18 H12 V12 H8 V18 H2 Z", this::showHome);
        profile = nav("Perfil", "M10 10 A4 4 0 1 0 10 2 A4 4 0 1 0 10 10 M2 18 Q2 12 10 12 Q18 12 18 18", this::showProfile);
        var spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        var logout = new Button("Sair da conta");
        logout.getStyleClass().add("logout-button");
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.setAlignment(Pos.CENTER_LEFT);
        logout.setOnAction(event -> onLogout.run());

        sidebar.getChildren().addAll(brand, label("NAVEGAÇÃO", "sidebar-section"), home,
            nav("Descobrir", "M8 2 A6 6 0 1 0 8 14 A6 6 0 1 0 8 2 M12 12 L18 18",
                () -> showContent(new DiscoverView(profiles))),
            nav("Amigos", "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18 M14 3 Q20 6 14 9 M16 12 Q20 14 20 18",
                () -> showUnavailable("Amigos")),
            nav("Mensagens", "M2 3 H18 V14 H9 L4 18 V14 H2 Z", () -> showUnavailable("Mensagens")),
            nav("Comunidades", "M2 3 H8 V9 H2 Z M12 3 H18 V9 H12 Z M2 13 H8 V19 H2 Z M12 13 H18 V19 H12 Z",
                () -> showUnavailable("Comunidades")),
            label("CONTA", "sidebar-section"), profile,
            nav("Configurações", "M10 2 V5 M10 15 V18 M2 10 H5 M15 10 H18 M4 4 L6 6 M14 14 L16 16 M4 16 L6 14 M14 6 L16 4 M14 10 A4 4 0 1 0 6 10 A4 4 0 1 0 14 10",
                () -> showUnavailable("Configurações")),
            spacer, logout);

        var account = label(session.email(), "header-account");
        account.setMaxWidth(220);
        var headerSpace = new Region();
        HBox.setHgrow(headerSpace, Priority.ALWAYS);
        var header = new HBox(12, pageName, headerSpace, account);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dashboard-header");

        content.getStyleClass().add("dashboard-content");
        var center = new BorderPane(content);
        center.setTop(header);
        var layout = new BorderPane(center);
        layout.getStyleClass().add("dashboard");
        layout.setLeft(sidebar);
        select(home);

        var scene = new Scene(layout, 1100, 720);
        scene.getStylesheets().add(getClass().getResource("dashboard.css").toExternalForm());
        stage.setTitle("Regor");
        stage.setMinWidth(800);
        stage.setMinHeight(550);
        stage.setScene(scene);
        stage.centerOnScreen();
    }

    private ToggleButton nav(String name, String path, Runnable action) {
        var button = new ToggleButton(name);
        var icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("navigation-icon");
        icon.setMouseTransparent(true);
        button.setGraphic(icon);
        button.getStyleClass().add("navigation-button");
        button.setToggleGroup(navigation);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setOnAction(event -> {
            button.setSelected(true);
            pageName.setText(name);
            action.run();
        });
        return button;
    }

    private void select(ToggleButton button) {
        button.setSelected(true);
        button.fire();
    }

    private void showHome() {
        var heading = label("Bem-vindo ao Regor", "page-title");
        var description = label("Organize seu perfil e encontre tudo o que está disponível no aplicativo.", "page-lead");
        var banner = new VBox(9, label("REGOR", "hero-kicker"),
            label("Seu espaço, do seu jeito.", "hero-title"),
            label("Gerencie suas informações e escolha o que deseja compartilhar.", "hero-copy"));
        banner.getStyleClass().add("home-hero");
        var edit = new Button("Editar meu perfil");
        edit.getStyleClass().add("profile-save");
        edit.setOnAction(event -> select(profile));
        var accountCard = new VBox(12, label("Meu perfil", "section-title"),
            label("Atualize seu nome, sua bio e as preferências de visibilidade.", "page-lead"), edit);
        accountCard.getStyleClass().add("profile-form");
        var note = new VBox(8, label("Em desenvolvimento", "section-title"),
            label("Amigos, mensagens, comunidades e configurações ainda não estão disponíveis.", "page-lead"));
        note.getStyleClass().add("profile-form");
        showScrollable(new VBox(18, heading, description, banner, accountCard, note));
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

    private void showProfile() {
        showScrollable(new ProfileView(profiles));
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
