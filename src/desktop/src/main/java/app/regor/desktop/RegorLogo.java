package app.regor.desktop;

import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

final class RegorLogo {
    static final Image ORIGINAL = new Image(RegorLogo.class.getResourceAsStream("/images/regor-logo.jpeg"));

    private RegorLogo() {}

    static ImageView dark(double size) {
        var view = new ImageView(ORIGINAL);
        view.setViewport(new Rectangle2D(
            ORIGINAL.getWidth() * 0.18, ORIGINAL.getHeight() * 0.165,
            ORIGINAL.getWidth() * 0.61, ORIGINAL.getHeight() * 0.665));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    static Group light(double size) {
        var mark = dark(size);
        var white = new Rectangle(mark.getLayoutBounds().getWidth(), mark.getLayoutBounds().getHeight());
        white.setFill(Color.WHITE);
        mark.setEffect(new ColorAdjust(0, -1, 0.04, 0.78));
        mark.setBlendMode(BlendMode.DIFFERENCE);
        var inverted = new StackPane(white, mark);
        inverted.setMaxSize(size, size);
        double trim = size / 76;
        inverted.setClip(new Rectangle(trim, trim, size - 2 * trim, size - 2 * trim));
        var stencil = new Group(inverted);
        stencil.setBlendMode(BlendMode.SCREEN);
        return stencil;
    }
}
