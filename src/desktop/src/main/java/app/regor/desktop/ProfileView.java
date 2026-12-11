package app.regor.desktop;

import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

final class ProfileView extends VBox {
    private final SupabaseProfiles profiles;
    private final TextField name = new TextField();
    private final TextArea bio = new TextArea();
    private final CheckBox discoverable = new CheckBox("Aparecer em Descobrir");
    private final Button save = new Button("Salvar perfil");
    private final Button retry = new Button("Tentar novamente");
    private final Button reset = new Button("Desfazer alterações");
    private SupabaseProfiles.Profile original;
    private boolean editing;
    private boolean saving;
    private final InlineStatus status = new InlineStatus();

    ProfileView(SupabaseProfiles profiles, SupabaseOnboarding onboarding) {
        super(18);
        this.profiles = profiles;
        setMaxWidth(960);

        var title = new Label("Meu perfil");
        title.getStyleClass().add("page-title");
        var subtitle = new Label("Edite suas informações públicas e escolha como deseja aparecer no Regor.");
        subtitle.getStyleClass().add("page-lead");
        subtitle.setWrapText(true);

        var label = new Label("Nome de exibição");
        label.getStyleClass().add("field-label");
        label.setLabelFor(name);
        name.setPromptText("Como você quer ser chamado?");
        var nameCount = new Label();
        nameCount.getStyleClass().add("profile-count");
        nameCount.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
            () -> characterCount(name.getText().strip()) + " / " + SupabaseProfiles.MAX_NAME_LENGTH,
            name.textProperty()));
        var nameSpacer = new Region();
        HBox.setHgrow(nameSpacer, Priority.ALWAYS);
        var nameHeader = new HBox(8, label, nameSpacer, nameCount);
        nameHeader.setAlignment(Pos.CENTER_LEFT);

        var bioLabel = new Label("Bio (opcional)");
        bioLabel.getStyleClass().add("field-label");
        bioLabel.setLabelFor(bio);
        bio.setPromptText("Escreva um pouco sobre seus interesses, estudos ou hobbies…");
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

        var visibilityHelp = new Label("Seu nome de exibição e sua bio aparecem em Descobrir para outras contas quando esta opção está marcada. Desmarque antes de salvar para manter o perfil oculto.");
        visibilityHelp.getStyleClass().add("profile-count");
        visibilityHelp.setWrapText(true);
        var visibility = new VBox(6, discoverable, visibilityHelp);
        var privacyTitle = new Label("Visibilidade do perfil");
        privacyTitle.getStyleClass().add("section-title");
        var hint = new Label("Evite inserir telefone, endereço ou outros dados pessoais na bio.");
        hint.getStyleClass().add("profile-count");
        hint.setWrapText(true);

        var actions = new FlowPane(10, 10, save, reset, retry);
        var form = new VBox(14,
            new VBox(6, nameHeader, name),
            new VBox(6, bioHeader, bio, hint),
            new Separator(),
            privacyTitle,
            visibility,
            actions,
            status);
        form.getStyleClass().add("profile-form");

        save.getStyleClass().add("profile-save");
        save.setOnAction(event -> saveProfile());
        reset.getStyleClass().add("secondary-button");
        retry.getStyleClass().add("secondary-button");
        reset.setOnAction(event -> {
            if (original != null) {
                setProfile(original);
                status.info("Alterações desfeitas.");
            }
        });
        name.textProperty().addListener((obs, old, value) -> updateActions());
        bio.textProperty().addListener((obs, old, value) -> updateActions());
        discoverable.selectedProperty().addListener((obs, old, value) -> updateActions());
        name.setOnAction(event -> {
            if (!save.isDisabled()) {
                saveProfile();
            }
        });
        retry.managedProperty().bind(retry.visibleProperty());
        retry.setOnAction(event -> loadProfile());

        var age = new Label();
        age.getStyleClass().add("page-lead");
        age.setVisible(false);
        age.managedProperty().bind(age.visibleProperty());

        var profileIcon = new StackPane(RegorLogo.transparentMark(50, true));
        profileIcon.getStyleClass().add("profile-symbol");
        profileIcon.setMinSize(78, 78);
        profileIcon.setMaxSize(78, 78);

        var display = new Label();
        display.getStyleClass().add("section-title");
        display.textProperty().bind(javafx.beans.binding.Bindings.when(name.textProperty().isEmpty())
            .then("Seu perfil").otherwise(name.textProperty()));
        display.setWrapText(true);

        var visPill = RegorUi.badge("Visível em Descobrir", "pill-success");
        Runnable syncPill = () -> {
            boolean vis = discoverable.isSelected();
            visPill.setText(vis ? "Visível em Descobrir" : "Perfil oculto");
            visPill.getStyleClass().setAll("status-pill", vis ? "pill-success" : "pill-neutral");
        };
        discoverable.selectedProperty().addListener((obs, o, n) -> syncPill.run());
        syncPill.run();

        var titleRow = new FlowPane(10, 6, display, visPill);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        var header = new HBox(18, profileIcon, new VBox(6, titleRow, age));
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("profile-form");

        getChildren().addAll(new VBox(4, title, subtitle), header, form);
        onboarding.ownAge().whenComplete((years, error) -> Platform.runLater(() -> {
            if (error == null && years.isPresent()) {
                age.setText("Idade verificada: " + years.getAsInt() + " anos (informação privada)");
                age.setVisible(true);
            }
        }));
        loadProfile();
    }

    private void loadProfile() {
        setEditing(false);
        retry.setVisible(false);
        status.loading("Carregando seu perfil…");
        profiles.load().whenComplete((current, error) -> Platform.runLater(() -> {
            if (error != null) {
                status.error(errorMessage(error));
                retry.setVisible(true);
                return;
            }
            original = current.orElse(new SupabaseProfiles.Profile("", "", true));
            setProfile(original);
            if (current.isPresent()) status.clear();
            else status.info("Escolha um nome de exibição e revise a visibilidade antes de salvar.");
            setEditing(true);
        }));
    }

    private void saveProfile() {
        if (!editing || save.isDisabled()) {
            return;
        }
        String displayName = name.getText().strip();
        String biography = bio.getText().strip();
        if (displayName.isBlank() || characterCount(displayName) > SupabaseProfiles.MAX_NAME_LENGTH) {
            status.error("Informe um nome com 1 a 60 caracteres.");
            name.requestFocus();
            return;
        }
        if (characterCount(biography) > SupabaseProfiles.MAX_BIO_LENGTH) {
            status.error("A bio pode ter até 160 caracteres.");
            bio.requestFocus();
            return;
        }
        var profile = new SupabaseProfiles.Profile(displayName, biography, discoverable.isSelected());
        saving = true;
        setEditing(false);
        status.loading("Salvando perfil…");
        save.setText("Salvando…");
        profiles.save(profile).whenComplete((saved, error) -> Platform.runLater(() -> {
            saving = false;
            save.setText("Salvar perfil");
            if (error != null) {
                setEditing(true);
                status.error(errorMessage(error));
                return;
            }
            original = saved;
            setProfile(saved);
            setEditing(true);
            status.success("Perfil salvo com sucesso.");
        }));
    }

    private void setProfile(SupabaseProfiles.Profile profile) {
        name.setText(profile.displayName());
        bio.setText(profile.bio());
        discoverable.setSelected(profile.discoverable());
    }

    private void setEditing(boolean editing) {
        this.editing = editing;
        name.setDisable(!editing);
        bio.setDisable(!editing);
        discoverable.setDisable(!editing);
        updateActions();
    }

    boolean hasUnsavedChanges() {
        var current = new SupabaseProfiles.Profile(name.getText().strip(), bio.getText().strip(), discoverable.isSelected());
        return original != null && !original.equals(current);
    }

    boolean isSaving() {
        return saving;
    }

    private void updateActions() {
        boolean dirty = hasUnsavedChanges();
        save.setDisable(!editing || !dirty);
        reset.setDisable(!editing || !dirty);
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
