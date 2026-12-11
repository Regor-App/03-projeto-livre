package app.regor.desktop;

import java.util.Locale;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/** Shared visual primitives: vector icons, deterministic initial avatars, badges and empty states. */
final class RegorUi {
    private static final int AVATAR_VARIANTS = 5;

    private RegorUi() {}

    static SVGPath icon(String path) {
        return icon(path, "navigation-icon");
    }

    static SVGPath icon(String path, String styleClass) {
        var svg = new SVGPath();
        svg.setContent(path);
        svg.getStyleClass().add(styleClass);
        svg.setMouseTransparent(true);
        return svg;
    }

    static StackPane iconBox(String path, double size) {
        var box = new StackPane(icon(path));
        box.getStyleClass().add("home-symbol");
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    static StackPane avatar(String displayName, double size) {
        String text = initials(displayName);
        int variant = Math.floorMod(displayName == null ? 0 : displayName.strip().toLowerCase(Locale.ROOT).hashCode(), AVATAR_VARIANTS);
        var initialsLabel = new Label(text);
        initialsLabel.getStyleClass().add("avatar-initials");
        if (size <= 28) {
            initialsLabel.getStyleClass().add("avatar-initials-sm");
        } else if (size >= 50) {
            initialsLabel.getStyleClass().add("avatar-initials-lg");
        }
        var circle = new StackPane(initialsLabel);
        circle.getStyleClass().addAll("avatar-badge", "avatar-" + variant);
        circle.setMinSize(size, size);
        circle.setPrefSize(size, size);
        circle.setMaxSize(size, size);
        circle.setMouseTransparent(true);
        return circle;
    }

    static String initials(String displayName) {
        if (displayName == null || displayName.isBlank()) return "R";
        String[] parts = displayName.strip().split("\\s+");
        String first = firstLetter(parts[0]);
        if (parts.length == 1) return first;
        String last = firstLetter(parts[parts.length - 1]);
        return (first + last).toUpperCase(Locale.ROOT);
    }

    private static String firstLetter(String word) {
        if (word.isEmpty()) return "";
        int cp = word.codePointAt(0);
        return new String(Character.toChars(cp)).toUpperCase(Locale.ROOT);
    }

    static Label badge(String text, String variantClass) {
        var pill = new Label(text);
        pill.getStyleClass().addAll("status-pill", variantClass);
        pill.setWrapText(false);
        return pill;
    }

    static VBox emptyState(String svgPath, String titleText, String subtitleText) {
        var symbol = iconBox(svgPath, 52);
        var heading = new Label(titleText);
        heading.getStyleClass().add("section-title");
        heading.setWrapText(true);
        var lead = new Label(subtitleText);
        lead.getStyleClass().add("page-lead");
        lead.setWrapText(true);
        lead.setMaxWidth(480);
        lead.setAlignment(Pos.CENTER);
        lead.setStyle("-fx-text-alignment: center;");
        var box = new VBox(10, symbol, heading, lead);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-panel");
        return box;
    }
}
