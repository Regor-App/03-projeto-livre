package app.regor.desktop;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

public final class RegorApplication extends Application {
    private AuthView auth;
    private Timeline opening;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Regor");
        stage.getIcons().add(RegorLogo.ORIGINAL);
        stage.setMinWidth(420);
        stage.setMinHeight(480);
        showOpening(stage);
        stage.show();
        opening.playFromStart();
    }

    private void showOpening(Stage stage) {
        var name = new Label("Regor");
        name.getStyleClass().addAll("auth-brand-name", "startup-name");
        var identity = new VBox(1, RegorLogo.light(144), name);
        identity.setAlignment(Pos.CENTER);
        identity.setOpacity(0.72);
        identity.setTranslateY(6);

        var accent = new Region();
        accent.getStyleClass().add("startup-accent");
        accent.setScaleX(0.16);
        var track = new StackPane(accent);
        track.getStyleClass().add("startup-track");
        track.setMaxWidth(116);
        var center = new VBox(22, identity, track);
        center.setAlignment(Pos.CENTER);
        var splash = new StackPane(center);
        splash.getStyleClass().addAll("auth-root", "auth-brand");
        splash.setAccessibleText("Abrindo Regor");
        var scene = authScene(splash);
        stage.setScene(scene);

        opening = new Timeline(
            new KeyFrame(Duration.millis(420),
                new KeyValue(identity.opacityProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(identity.translateYProperty(), 0, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(1600),
                new KeyValue(accent.scaleXProperty(), 1, Interpolator.EASE_BOTH)));
        opening.setOnFinished(event -> {
            opening = null;
            scene.setRoot(createAuth(stage));
        });
    }

    private void showAuth(Stage stage) {
        stage.setMinWidth(420);
        stage.setMinHeight(480);
        stage.setScene(authScene(createAuth(stage)));
    }

    private AuthView createAuth(Stage stage) {
        auth = new AuthView(ApiClient.fromEnvironment(), session -> {
            closeAuth();
            new DashboardView().show(stage, session, () -> showAuth(stage));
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
        }
        closeAuth();
    }
}
