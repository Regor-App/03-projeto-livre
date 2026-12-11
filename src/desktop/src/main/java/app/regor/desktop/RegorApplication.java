package app.regor.desktop;

import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class RegorApplication extends Application {
    private AuthView auth;
    private OpeningAnimation opening;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Regor");
        stage.getIcons().add(RegorLogo.ORIGINAL);
        if (java.util.prefs.Preferences.userNodeForPackage(RegorApplication.class)
                .getBoolean("skip-opening-animation", false)) {
            showAuth(stage);
            stage.show();
            OpeningAnimation.center(stage);
            return;
        }
        opening = new OpeningAnimation(() -> {
            showAuth(stage);
            stage.show();
            OpeningAnimation.center(stage);
            opening = null;
        });
        opening.show();
    }

    private void showAuth(Stage stage) {
        stage.setTitle("Regor " + AppVersion.current());
        stage.setOnCloseRequest(null);
        stage.setMinWidth(420);
        stage.setMinHeight(480);
        stage.setScene(authScene(createAuth(stage)));
    }

    private AuthView createAuth(Stage stage) {
        auth = new AuthView(ApiClient.fromEnvironment(), session -> {
            // Keep authentication view alive until the dashboard is ready.
            new DashboardView().show(stage, session, () -> showAuth(stage));
            closeAuth();
        });
        return auth;
    }

    private Scene authScene(Parent root) {
        var scene = new Scene(root, 1050, 690);
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        return scene;
    }

    private void closeAuth() {
        if (auth != null) {
            auth.dispose();
            auth = null;
        }
    }

    @Override
    public void stop() {
        if (opening != null) {
            opening.stop();
            opening = null;
        }
        closeAuth();
    }
}
