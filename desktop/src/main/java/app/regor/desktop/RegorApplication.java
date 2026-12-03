package app.regor.desktop;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class RegorApplication extends Application {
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
        var root = new VBox(18, name, subtitle, check, status);
        root.setAlignment(Pos.CENTER);
        var scene = new Scene(root, 800, 500);
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        stage.setTitle("Regor");
        stage.setMinWidth(420);
        stage.setMinHeight(320);
        stage.setScene(scene);
        stage.show();
    }
}
