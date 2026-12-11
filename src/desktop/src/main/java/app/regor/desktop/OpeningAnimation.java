package app.regor.desktop;

import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

final class OpeningAnimation {
    private static final double WIDTH = 560;
    private static final double HEIGHT = 304;
    private static final double TRACK_WIDTH = 220;
    private static final double PULSE_WIDTH = 76;

    private final Stage window = new Stage();
    private final Timeline animation;
    private AnimationTimer firstPaint;

    OpeningAnimation(Runnable onFinished) {
        // An opaque native window avoids invisible splash surfaces on some compositors.
        window.initStyle(StageStyle.UNDECORATED);
        window.setTitle("Abrindo Regor");
        window.getIcons().add(RegorLogo.ORIGINAL);
        window.setResizable(false);
        window.setAlwaysOnTop(true);

        var surface = new StackPane();
        surface.setMaxSize(WIDTH, HEIGHT);
        surface.setStyle("""
            -fx-background-color: radial-gradient(center 48% 18%, radius 92%, #6e0f2d, #1f131b 58%, #0e0a0d);
            -fx-background-radius: 24;
            -fx-border-color: rgba(255, 228, 235, 0.22);
            -fx-border-radius: 24;
            -fx-border-width: 1;
            """);

        // A quiet inset frame gives the splash definition without competing with the mark.
        var frame = new Region();
        frame.setStyle("-fx-border-color: rgba(255,246,241,0.10); -fx-border-radius: 17;");
        frame.setMouseTransparent(true);
        StackPane.setMargin(frame, new Insets(10));

        var version = caption("VERSÃO " + AppVersion.current(), "#ffa2b6");
        StackPane.setAlignment(version, Pos.TOP_RIGHT);
        StackPane.setMargin(version, new Insets(29, 30, 0, 0));

        var mark = RegorLogo.transparentMark(98, true);
        mark.setOpacity(1);
        mark.setScaleX(0.88);
        mark.setScaleY(0.88);

        var name = new Label("Regor");
        name.getStyleClass().addAll("auth-brand-name", "startup-name");
        name.setStyle("-fx-font-family: 'Plus Jakarta Sans', 'System'; -fx-font-size: 74px; -fx-font-weight: 800; -fx-text-fill: #fffefc;");
        var wordmark = new VBox(name);
        wordmark.setAlignment(Pos.CENTER);
        wordmark.setOpacity(1);
        wordmark.setTranslateY(9);

        var identity = new HBox(16, mark, wordmark);
        identity.setAlignment(Pos.CENTER);
        identity.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        identity.setTranslateY(-14);

        // This is an activity indicator, not a percentage of backend readiness.
        var pulse = new Rectangle(PULSE_WIDTH, 3, Color.web("#f43f5e"));
        pulse.setArcWidth(3);
        pulse.setArcHeight(3);
        pulse.setTranslateX(-PULSE_WIDTH);
        var track = new StackPane(pulse);
        track.setAlignment(Pos.CENTER_LEFT);
        track.setMinSize(TRACK_WIDTH, 3);
        track.setPrefSize(TRACK_WIDTH, 3);
        track.setMaxSize(TRACK_WIDTH, 3);
        track.setStyle("-fx-background-color: rgba(255,246,241,0.18); -fx-background-radius: 3;");
        var trackClip = new Rectangle(TRACK_WIDTH, 3);
        trackClip.setArcWidth(3);
        trackClip.setArcHeight(3);
        track.setClip(trackClip);

        var activity = new VBox(track);
        activity.setAlignment(Pos.CENTER);
        activity.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        activity.setOpacity(1);
        StackPane.setAlignment(activity, Pos.BOTTOM_CENTER);
        StackPane.setMargin(activity, new Insets(0, 0, 39, 0));

        surface.getChildren().addAll(frame, version, identity, activity);
        surface.setAccessibleText("Abrindo Regor");

        var root = new StackPane(surface);
        root.getStyleClass().addAll("auth-root", "startup-root");
        root.setStyle("-fx-background-color: #0e0a0d;");
        var scene = new Scene(root, WIDTH, HEIGHT, Color.web("#0e0a0d"));
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        window.setScene(scene);

        animation = new Timeline(
            new KeyFrame(Duration.ZERO,
                new KeyValue(mark.scaleXProperty(), 0.88),
                new KeyValue(mark.scaleYProperty(), 0.88),
                new KeyValue(wordmark.translateYProperty(), 9),
                new KeyValue(pulse.translateXProperty(), -PULSE_WIDTH)),
            new KeyFrame(Duration.millis(420),
                new KeyValue(mark.scaleXProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(mark.scaleYProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(wordmark.translateYProperty(), 0, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(1050),
                new KeyValue(pulse.translateXProperty(), TRACK_WIDTH, Interpolator.EASE_BOTH)),
            new KeyFrame(Duration.millis(1051),
                new KeyValue(pulse.translateXProperty(), -PULSE_WIDTH, Interpolator.DISCRETE)),
            new KeyFrame(Duration.millis(2200),
                new KeyValue(pulse.translateXProperty(), TRACK_WIDTH, Interpolator.EASE_BOTH)),
            new KeyFrame(Duration.millis(2300)));
        animation.setOnFinished(event -> {
            try {
                window.setAlwaysOnTop(false);
                onFinished.run();
            } finally {
                window.close();
            }
        });
    }

    private static Label caption(String text, String color) {
        var label = new Label(text);
        label.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
        return label;
    }

    void show() {
        window.sizeToScene();
        window.show();
        center(window);
        window.toFront();

        // Wait for JavaFX pulses after the native window is shown before timing the splash.
        firstPaint = new AnimationTimer() {
            private long firstPulse = -1;

            @Override
            public void handle(long now) {
                if (firstPulse < 0) {
                    firstPulse = now;
                    return;
                }
                if (now - firstPulse < 150_000_000L) return;
                stop();
                firstPaint = null;
                if (window.isShowing()) animation.playFromStart();
            }
        };
        firstPaint.start();
    }

    static void center(Stage stage) {
        var bounds = Screen.getPrimary().getVisualBounds();
        stage.setX(bounds.getMinX() + (bounds.getWidth() - stage.getWidth()) / 2);
        stage.setY(bounds.getMinY() + (bounds.getHeight() - stage.getHeight()) / 2);
    }

    void stop() {
        if (firstPaint != null) {
            firstPaint.stop();
            firstPaint = null;
        }
        animation.stop();
        window.close();
    }
}
