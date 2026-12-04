package app.regor.desktop;

import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class ProfileView extends VBox {
    private final SupabaseProfiles profiles;
    private final TextField name = new TextField();
    private final Button save = new Button("Salvar nome");
    private final Button retry = new Button("Tentar novamente");
    private final Label status = new Label();

    ProfileView(SupabaseProfiles profiles) {
        super(16);
        this.profiles = profiles;
        var title = new Label("Meu perfil");
        title.getStyleClass().add("page-title");
        var label = new Label("Nome de exibição");
        label.setLabelFor(name);
        name.setPromptText("Como você quer ser chamado?");
        var form = new VBox(12, label, name, new HBox(12, save, retry), status);
        form.getStyleClass().add("profile-form");
        form.setMaxWidth(480);
        status.setWrapText(true);

        save.getStyleClass().add("profile-save");
        save.setOnAction(event -> saveName());
        name.setOnAction(event -> {
            if (!save.isDisabled()) {
                saveName();
            }
        });
        retry.managedProperty().bind(retry.visibleProperty());
        retry.setOnAction(event -> loadName());
        getChildren().addAll(title, form);
        loadName();
    }

    private void loadName() {
        setEditing(false);
        retry.setVisible(false);
        status.setText("Carregando seu perfil…");
        profiles.load().whenComplete((current, error) -> Platform.runLater(() -> {
            if (error != null) {
                status.setText(errorMessage(error));
                retry.setVisible(true);
                return;
            }
            name.setText(current.orElse(""));
            status.setText(current.isPresent() ? "" : "Escolha um nome de exibição para começar.");
            setEditing(true);
        }));
    }

    private void saveName() {
        String displayName = name.getText().strip();
        if (displayName.isBlank() || displayName.codePointCount(0, displayName.length()) > 60) {
            status.setText("Informe um nome com 1 a 60 caracteres.");
            name.requestFocus();
            return;
        }
        setEditing(false);
        status.setText("Salvando…");
        profiles.save(displayName).whenComplete((saved, error) -> Platform.runLater(() -> {
            setEditing(true);
            if (error != null) {
                status.setText(errorMessage(error));
                return;
            }
            name.setText(saved);
            status.setText("Nome salvo.");
        }));
    }

    private void setEditing(boolean editing) {
        name.setDisable(!editing);
        save.setDisable(!editing);
    }

    private static String errorMessage(Throwable error) {
        Throwable cause = error instanceof CompletionException ? error.getCause() : error;
        return cause instanceof IllegalStateException
            ? cause.getMessage() : "Não foi possível acessar seu perfil. Confira a conexão.";
    }
}
