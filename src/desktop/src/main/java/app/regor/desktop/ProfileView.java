package app.regor.desktop;

import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

final class ProfileView extends VBox {
    private final SupabaseProfiles profiles;
    private final TextField name = new TextField();
    private final TextArea bio = new TextArea();
    private final CheckBox discoverable = new CheckBox("Aparecer em Descobrir");
    private final Button save = new Button("Salvar perfil");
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
        var bioLabel = new Label("Bio (opcional)");
        bioLabel.setLabelFor(bio);
        bio.setPromptText("Escreva um pouco sobre você.");
        bio.setWrapText(true);
        bio.setPrefRowCount(3);
        var count = new Label();
        count.getStyleClass().add("profile-count");
        count.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
            () -> characterCount(bio.getText().strip()) + " / " + SupabaseProfiles.MAX_BIO_LENGTH,
            bio.textProperty()));
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var bioHeader = new HBox(8, bioLabel, spacer, count);
        bioHeader.setAlignment(Pos.CENTER_LEFT);
        var visibilityHelp = new Label("Quem estiver conectado ao Regor poderá ver seu nome de exibição e sua bio.");
        visibilityHelp.getStyleClass().add("profile-count");
        visibilityHelp.setWrapText(true);
        var visibility = new VBox(4, discoverable, visibilityHelp);
        var form = new VBox(12, label, name, bioHeader, bio, visibility, new HBox(12, save, retry), status);
        form.getStyleClass().add("profile-form");
        form.setMaxWidth(480);
        status.setWrapText(true);

        save.getStyleClass().add("profile-save");
        save.setOnAction(event -> saveProfile());
        name.setOnAction(event -> {
            if (!save.isDisabled()) {
                saveProfile();
            }
        });
        retry.managedProperty().bind(retry.visibleProperty());
        retry.setOnAction(event -> loadProfile());
        getChildren().addAll(title, form);
        loadProfile();
    }

    private void loadProfile() {
        setEditing(false);
        retry.setVisible(false);
        status.setText("Carregando seu perfil…");
        profiles.load().whenComplete((current, error) -> Platform.runLater(() -> {
            if (error != null) {
                status.setText(errorMessage(error));
                retry.setVisible(true);
                return;
            }
            setProfile(current.orElse(new SupabaseProfiles.Profile("", "", false)));
            status.setText(current.isPresent() ? "" : "Escolha um nome de exibição para começar.");
            setEditing(true);
        }));
    }

    private void saveProfile() {
        String displayName = name.getText().strip();
        String biography = bio.getText().strip();
        if (displayName.isBlank() || characterCount(displayName) > SupabaseProfiles.MAX_NAME_LENGTH) {
            status.setText("Informe um nome com 1 a 60 caracteres.");
            name.requestFocus();
            return;
        }
        if (characterCount(biography) > SupabaseProfiles.MAX_BIO_LENGTH) {
            status.setText("A bio pode ter até 160 caracteres.");
            bio.requestFocus();
            return;
        }
        var profile = new SupabaseProfiles.Profile(displayName, biography, discoverable.isSelected());
        setEditing(false);
        status.setText("Salvando…");
        profiles.save(profile).whenComplete((saved, error) -> Platform.runLater(() -> {
            setEditing(true);
            if (error != null) {
                status.setText(errorMessage(error));
                return;
            }
            setProfile(saved);
            status.setText("Perfil salvo.");
        }));
    }

    private void setProfile(SupabaseProfiles.Profile profile) {
        name.setText(profile.displayName());
        bio.setText(profile.bio());
        discoverable.setSelected(profile.discoverable());
    }

    private void setEditing(boolean editing) {
        name.setDisable(!editing);
        bio.setDisable(!editing);
        discoverable.setDisable(!editing);
        save.setDisable(!editing);
    }

    private static int characterCount(String value) {
        return value.codePointCount(0, value.length());
    }

    private static String errorMessage(Throwable error) {
        Throwable cause = error instanceof CompletionException ? error.getCause() : error;
        return cause instanceof IllegalStateException
            ? cause.getMessage() : "Não foi possível acessar seu perfil. Confira a conexão.";
    }
}
