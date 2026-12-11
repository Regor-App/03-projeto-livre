package app.regor.desktop;

import javafx.scene.control.Dialog;
import javafx.stage.Window;

final class RegorDialogs {
    private RegorDialogs() {}

    static void style(Dialog<?> dialog, Window owner) {
        var pane = dialog.getDialogPane();
        pane.getStylesheets().add(RegorDialogs.class.getResource("dashboard.css").toExternalForm());
        pane.getStyleClass().addAll("dashboard", "regor-dialog");
        if (owner != null && owner.getScene() != null
                && owner.getScene().getRoot().getStyleClass().stream().anyMatch(
                    style -> style.equals("dark-dashboard") || style.equals("auth-root") || style.equals("onboarding-root"))) {
            pane.getStyleClass().add("dark-dashboard");
        }
    }
}
