package app.regor.desktop;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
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

    OpeningAnimation(Runnable onFinished) {
        boolean transparent = Platform.isSupported(ConditionalFeature.TRANSPARENT_WINDOW);
        window.initStyle(transparent ? StageStyle.TRANSPARENT : StageStyle.UNDECORATED);
        window.setTitle("Abrindo Regor");
        window.getIcons().add(RegorLogo.ORIGINAL);
        window.setResizable(false);

        var surface = new StackPane();
        surface.setMaxSize(WIDTH, HEIGHT);
        surface.setStyle("""
            -fx-background-color: radial-gradient(center 48% 22%, radius 94%, #96121e, #790811 58%, #51060d);
            -fx-background-radius: 24;
            -fx-border-color: rgba(255, 246, 241, 0.20);
            -fx-border-radius: 24;
            -fx-border-width: 1;
            """);
        if (transparent) {
            surface.setStyle(surface.getStyle()
                + "-fx-effect: dropshadow(gaussian, rgba(49, 4, 9, 0.35), 18, 0.12, 0, 5);");
        }

        // A quiet inset frame gives the splash definition without competing with the mark.
        var frame = new Region();
        frame.setStyle("-fx-border-color: rgba(255,246,241,0.10); -fx-border-radius: 17;");
        frame.setMouseTransparent(true);
        StackPane.setMargin(frame, new Insets(10));

        var version = caption("VERSÃO " + AppVersion.current(), "#f1c6c3");
        StackPane.setAlignment(version, Pos.TOP_RIGHT);
        StackPane.setMargin(version, new Insets(29, 30, 0, 0));

        var mark = RegorLogo.light(88);
        mark.setOpacity(0);
        mark.setScaleX(0.88);
        mark.setScaleY(0.88);

        var name = new Label("Regor");
        name.getStyleClass().addAll("auth-brand-name", "startup-name");
        name.setStyle("-fx-font-size: 60px; -fx-text-fill: #fffefc;");
        var subtitle = new Label("Conexões começam aqui");
        subtitle.setStyle("-fx-font-size: 15px; -fx-text-fill: #f4cfca;");
        var wordmark = new VBox(-3, name, subtitle);
        wordmark.setAlignment(Pos.CENTER_LEFT);
        wordmark.setOpacity(0);
        wordmark.setTranslateY(9);

        var identity = new HBox(20, mark, wordmark);
        identity.setAlignment(Pos.CENTER);
        identity.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        identity.setTranslateY(-19);

        // This is an activity indicator, not a percentage of backend readiness.
        var pulse = new Rectangle(PULSE_WIDTH, 3, Color.web("#f5b4ab"));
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

        var status = caption("Iniciando Regor", "#f7ded8");
        var activity = new VBox(12, track, status);
        activity.setAlignment(Pos.CENTER);
        activity.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        activity.setOpacity(0);
        StackPane.setAlignment(activity, Pos.BOTTOM_CENTER);
        StackPane.setMargin(activity, new Insets(0, 0, 39, 0));

        surface.getChildren().addAll(frame, version, identity, activity);
        surface.setOpacity(0);
        surface.setTranslateY(5);
        surface.setAccessibleText("Abrindo Regor");

        var root = new StackPane(surface);
        root.getStyleClass().addAll("auth-root", "startup-root");
        // Keep the non-transparent fallback solid on platforms without shaped windows.
        root.setStyle(transparent ? "-fx-background-color: transparent;"
            : "-fx-background-color: #790811;");
        double margin = transparent ? 20 : 0;
        root.setPadding(new Insets(margin));
        var scene = new Scene(root, WIDTH + 2 * margin, HEIGHT + 2 * margin,
            transparent ? Color.TRANSPARENT : Color.web("#790811"));
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        window.setScene(scene);

        animation = new Timeline(
            new KeyFrame(Duration.ZERO,
                new KeyValue(surface.opacityProperty(), 0),
                new KeyValue(surface.translateYProperty(), 5),
                new KeyValue(mark.opacityProperty(), 0),
                new KeyValue(mark.scaleXProperty(), 0.88),
                new KeyValue(mark.scaleYProperty(), 0.88),
                new KeyValue(wordmark.opacityProperty(), 0),
                new KeyValue(wordmark.translateYProperty(), 9),
                new KeyValue(activity.opacityProperty(), 0),
                new KeyValue(pulse.translateXProperty(), -PULSE_WIDTH)),
            new KeyFrame(Duration.millis(220),
                new KeyValue(surface.opacityProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(surface.translateYProperty(), 0, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(420),
                new KeyValue(mark.opacityProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(mark.scaleXProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(mark.scaleYProperty(), 1, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(160),
                new KeyValue(wordmark.opacityProperty(), 0),
                new KeyValue(wordmark.translateYProperty(), 9)),
            new KeyFrame(Duration.millis(520),
                new KeyValue(wordmark.opacityProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(wordmark.translateYProperty(), 0, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(480),
                new KeyValue(activity.opacityProperty(), 0),
                new KeyValue(pulse.translateXProperty(), -PULSE_WIDTH)),
            new KeyFrame(Duration.millis(680),
                new KeyValue(activity.opacityProperty(), 1, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(1120),
                new KeyValue(pulse.translateXProperty(), TRACK_WIDTH, Interpolator.EASE_BOTH)),
            new KeyFrame(Duration.millis(1121),
                new KeyValue(pulse.translateXProperty(), -PULSE_WIDTH, Interpolator.DISCRETE)),
            new KeyFrame(Duration.millis(1760),
                new KeyValue(pulse.translateXProperty(), TRACK_WIDTH, Interpolator.EASE_BOTH)));
        animation.setOnFinished(event -> {
            try {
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
        window.centerOnScreen();
        window.show();
        animation.playFromStart();
    }

    void stop() {
        animation.stop();
        window.close();
    }
}
