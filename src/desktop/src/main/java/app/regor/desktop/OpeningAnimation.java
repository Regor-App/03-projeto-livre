package app.regor.desktop;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

final class OpeningAnimation {
    private final Stage window = new Stage();
    private final Timeline animation;

    OpeningAnimation(Runnable onFinished) {
        boolean transparent = Platform.isSupported(ConditionalFeature.TRANSPARENT_WINDOW);
        window.initStyle(transparent ? StageStyle.TRANSPARENT : StageStyle.UNDECORATED);
        window.setTitle("Abrindo Regor");
        window.setResizable(false);

        var panel = new Region();
        panel.getStyleClass().add("startup-panel");
        panel.setMaxSize(440, 164);
        panel.setOpacity(0.12);
        panel.setScaleX(0.62);

        var mark = RegorLogo.light(106);
        mark.setOpacity(0);
        mark.setScaleX(0.48);
        mark.setScaleY(0.48);

        var name = new Label("Regor");
        name.getStyleClass().addAll("auth-brand-name", "startup-name");
        var accent = new Region();
        accent.getStyleClass().add("startup-accent");
        accent.setMaxWidth(92);
        accent.setScaleX(0);
        var wordmark = new VBox(1, name, accent);
        wordmark.setAlignment(Pos.CENTER_LEFT);
        wordmark.setMaxWidth(220);
        wordmark.setMaxHeight(Region.USE_PREF_SIZE);
        wordmark.setTranslateX(74);
        wordmark.setOpacity(0);
        var reveal = new Rectangle();
        reveal.heightProperty().bind(wordmark.heightProperty());
        wordmark.setClip(reveal);

        var lockup = new StackPane(panel, mark, wordmark);
        lockup.setAccessibleText("Abrindo Regor");
        var splash = new StackPane(lockup);
        splash.getStyleClass().addAll("auth-root", "startup-root");
        var scene = new Scene(splash, 520, 230, transparent ? Color.TRANSPARENT : Color.web("#790811"));
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        window.setScene(scene);

        animation = new Timeline(
            new KeyFrame(Duration.millis(240),
                new KeyValue(panel.opacityProperty(), 0.95, Interpolator.EASE_OUT),
                new KeyValue(mark.opacityProperty(), 1, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(360),
                new KeyValue(mark.scaleXProperty(), 1.06, Interpolator.EASE_OUT),
                new KeyValue(mark.scaleYProperty(), 1.06, Interpolator.EASE_OUT),
                new KeyValue(mark.translateXProperty(), 0)),
            new KeyFrame(Duration.millis(420),
                new KeyValue(wordmark.opacityProperty(), 1),
                new KeyValue(reveal.widthProperty(), 0)),
            new KeyFrame(Duration.millis(730),
                new KeyValue(mark.translateXProperty(), -134, Interpolator.EASE_BOTH),
                new KeyValue(mark.scaleXProperty(), 1, Interpolator.EASE_BOTH),
                new KeyValue(mark.scaleYProperty(), 1, Interpolator.EASE_BOTH),
                new KeyValue(panel.scaleXProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(reveal.widthProperty(), 220, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(900),
                new KeyValue(accent.scaleXProperty(), 1, Interpolator.EASE_OUT)),
            new KeyFrame(Duration.millis(1380),
                new KeyValue(lockup.opacityProperty(), 1)),
            new KeyFrame(Duration.millis(1720),
                new KeyValue(lockup.opacityProperty(), 0, Interpolator.EASE_IN)));
        animation.setOnFinished(event -> {
            onFinished.run();
            window.close();
        });
    }

    void show() {
        window.centerOnScreen();
        window.show();
        animation.playFromStart();
    }

    void stop() {
        animation.stop();
        window.close();
    }
}
