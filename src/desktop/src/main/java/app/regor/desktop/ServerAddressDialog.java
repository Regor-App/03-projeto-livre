package app.regor.desktop;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;

final class ServerAddressDialog {
    private final Dialog<String> dialog = new Dialog<>();
    private final TextField address = new TextField();
    private final InlineStatus status = new InlineStatus();
    private final Button test = new Button("Testar conexão");
    private final Button reset = new Button("Restaurar padrão");
    private final Button save;
    private final ApiClient api;
    private long generation;

    ServerAddressDialog(Window owner, ApiClient api, Consumer<String> onSaved) {
        this.api = api;
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        RegorDialogs.style(dialog, owner);
        dialog.setTitle("Endereço do servidor");

        var heading = new Label("Configurar servidor");
        heading.getStyleClass().add("section-title");
        var lead = new Label("Informe o endereço HTTP ou HTTPS do backend Regor (por exemplo, http://localhost:12345).");
        lead.setWrapText(true);
        lead.getStyleClass().add("page-lead");

        var fieldLabel = new Label("Endereço do servidor");
        fieldLabel.getStyleClass().add("field-label");
        fieldLabel.setLabelFor(address);
        address.setPromptText("http://localhost:12345");
        address.setText(api.baseUrl());

        test.getStyleClass().add("secondary-button");
        test.setOnAction(event -> testConnection());
        reset.getStyleClass().add("secondary-button");
        reset.setOnAction(event -> {
            address.setText(ServerConfig.defaultUrl());
            status.info("Endereço padrão preenchido. Clique em Salvar para aplicar.");
        });
        var helpers = new HBox(10, test, reset);
        helpers.setAlignment(Pos.CENTER_LEFT);

        var content = new VBox(12, heading, lead, new VBox(6, fieldLabel, address), helpers, status);
        content.setPrefWidth(420);
        dialog.getDialogPane().setContent(content);

        var saveType = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        save = (Button) dialog.getDialogPane().lookupButton(saveType);
        save.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            try {
                String saved = ServerConfig.save(address.getText());
                api.setBaseUrl(saved);
                dialog.setResult(saved);
                dialog.close();
                onSaved.accept(saved);
            } catch (IllegalArgumentException error) {
                status.error(error.getMessage());
                address.requestFocus();
            }
        });
        address.setOnAction(event -> save.fire());
        dialog.setOnShown(event -> {
            address.requestFocus();
            address.selectAll();
        });
    }

    void show() {
        dialog.show();
    }

    void close() {
        dialog.close();
    }

    private void testConnection() {
        String candidate;
        try {
            candidate = ServerConfig.normalize(address.getText());
        } catch (IllegalArgumentException error) {
            status.error(error.getMessage());
            return;
        }
        long attempt = ++generation;
        long start = System.nanoTime();
        test.setDisable(true);
        status.loading("Testando conexão com " + candidate + "…");
        api.checkHealth(candidate).orTimeout(6, TimeUnit.SECONDS).whenComplete((online, error) -> Platform.runLater(() -> {
            if (attempt != generation || !dialog.isShowing()) {
                return;
            }
            test.setDisable(false);
            long elapsed = Math.max(0, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
            if (error == null && Boolean.TRUE.equals(online)) {
                status.success("Servidor disponível (" + elapsed + " ms).");
            } else {
                status.error("Não foi possível conectar a " + candidate + ".");
            }
        }));
    }
}