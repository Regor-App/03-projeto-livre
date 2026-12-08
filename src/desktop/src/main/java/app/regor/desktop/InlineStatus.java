package app.regor.desktop;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/** Accessible, reusable feedback for asynchronous dashboard actions. */
final class InlineStatus extends HBox {
    private final ProgressIndicator progress = new ProgressIndicator();
    private final Label message = new Label();

    InlineStatus() {
        super(10);
        setAlignment(Pos.CENTER_LEFT);
        setMaxWidth(Double.MAX_VALUE);
        progress.setPrefSize(20, 20);
        progress.setMinSize(20, 20);
        progress.setMaxSize(20, 20);
        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(message, Priority.ALWAYS);
        getChildren().addAll(progress, message);
        getStyleClass().add("inline-status");
        managedProperty().bind(visibleProperty());
        progress.managedProperty().bind(progress.visibleProperty());
        clear();
    }

    void loading(String text) { show("loading", text, true); }
    void info(String text) { show("info", text, false); }
    void success(String text) { show("success", text, false); }
    void error(String text) { show("error", text, false); }

    void clear() {
        show("info", "", false);
    }

    private void show(String state, String text, boolean spinning) {
        getStyleClass().setAll("inline-status", "status-" + state);
        message.setText(text);
        setAccessibleText(text);
        progress.setVisible(spinning);
        setVisible(!text.isEmpty());
    }
}
