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

    // The original JPEG has a white background. Convert its grayscale
    // luminance to opacity so the loading mark blends into the scene.
    private static Image blackMark, whiteMark;

    static ImageView loadingMark(double size) { return transparentMark(size, false); }

    static ImageView transparentMark(double size, boolean light) {
        Image cached = light ? whiteMark : blackMark;
        if (cached == null) {
            cached = buildMark(light);
            if (light) whiteMark = cached; else blackMark = cached;
        }
        var view = dark(size);
        view.setImage(cached);
        return view;
    }

    private static Image buildMark(boolean light) {
        int width = (int) ORIGINAL.getWidth();
        int height = (int) ORIGINAL.getHeight();
        var transparent = new javafx.scene.image.WritableImage(width, height);
        var reader = ORIGINAL.getPixelReader();
        var writer = transparent.getPixelWriter();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                var pixel = reader.getColor(x, y);
                double luminance = 0.2126 * pixel.getRed()
                    + 0.7152 * pixel.getGreen() + 0.0722 * pixel.getBlue();
                double opacity = Math.max(0, Math.min(1, (0.97 - luminance) / 0.87));
                double shade = light ? 1 : 0;
                writer.setColor(x, y, new Color(shade, shade, shade, opacity));
            }
        }
        return transparent;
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
