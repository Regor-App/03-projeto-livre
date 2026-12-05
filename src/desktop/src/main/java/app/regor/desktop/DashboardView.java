package app.regor.desktop;

import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public final class DashboardView {

    private final VBox content = new VBox(16);

    void show(Stage stage, SupabaseAuth.Session session, Runnable onLogout) {
        var profiles = new SupabaseProfiles(SupabaseAuth.fromEnvironment(), session);

        Label logo = new Label("Regor");
        logo.getStyleClass().add("dashboard-logo");

        VBox sidebar = new VBox(8);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(230);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        sidebar.getChildren().addAll(
                logo,
                navigation("Inicio"),
                createButton("Descobrir", () -> content.getChildren().setAll(new DiscoverView(profiles))),
                navigation("Amigos"),
                navigation("Mensagens"),
                navigation("Comunidades"),
                createButton("Perfil", () -> showProfile(profiles)),
                navigation("Configuracoes"),
                spacer,
                createButton("Sair da conta", onLogout)
        );

        Label account = new Label(session.email());

        HBox header = new HBox(account);
        header.setAlignment(Pos.CENTER_RIGHT);
        header.getStyleClass().add("dashboard-header");

        content.getStyleClass().add("dashboard-content");

        BorderPane layout = new BorderPane();
        layout.getStyleClass().add("dashboard");
        layout.setLeft(sidebar);
        layout.setTop(header);
        layout.setCenter(content);

        navigate("Inicio");

        Scene scene = new Scene(layout, 1100, 700);

        scene.getStylesheets().add(
                getClass().getResource("dashboard.css").toExternalForm()
        );

        stage.setTitle("Regor");
        stage.setMinWidth(800);
        stage.setMinHeight(550);
        stage.setScene(scene);
        stage.centerOnScreen();
    }

    private Button navigation(String name) {
        return createButton(name, () -> navigate(name));
    }

    private void showProfile(SupabaseProfiles profiles) {
        var scroll = new ScrollPane(new ProfileView(profiles));
        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        content.getChildren().setAll(scroll);
    }

    private Button createButton(String text, Runnable action) {

        Button button = new Button(text);
        button.getStyleClass().add("navigation-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setOnAction(event -> action.run());

        return button;
    }

    private void navigate(String page) {

        Label title = new Label(page);
        title.getStyleClass().add("page-title");

        Label description = new Label(
                page.equals("Inicio")
                        ? "Bem-vindo ao Regor!"
                        : "Funcionalidade em desenvolvimento."
        );

        content.getChildren().setAll(title, description);
    }
}
