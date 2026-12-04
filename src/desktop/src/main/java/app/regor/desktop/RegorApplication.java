package app.regor.desktop;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

public final class RegorApplication extends Application {
    private AuthView auth;

    @Override
    public void start(Stage stage) {
        stage.getIcons().add(new Image(getClass().getResourceAsStream("/images/regor-logo.jpeg")));
        showAuth(stage);
        stage.show();
    }

    private void showAuth(Stage stage) {
        auth = new AuthView(ApiClient.fromEnvironment(), session -> {
            closeAuth();
            new DashboardView().show(stage, session, () -> showAuth(stage));
        });
        var scene = new Scene(auth, 1050, 690);
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        stage.setTitle("Regor");
        stage.setMinWidth(420);
        stage.setMinHeight(480);
        stage.setScene(scene);
    }

    private void closeAuth() {
        if (auth != null) {
            auth.dispose();
            auth = null;
        }
    }

    @Override
    public void stop() {
        closeAuth();
    }
}
