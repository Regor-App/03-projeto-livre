package app.regor.desktop;

import java.util.UUID;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class StudyWorkspaceView extends VBox {
    private final StudyWorkspace model;
    private final ComboBox<StudyWorkspace.Topic> topics = new ComboBox<>();
    private final TextArea body = new TextArea();
    private final VBox saved = new VBox(10);
    private final Label status = label("", "page-lead");
    private UUID editing;

    StudyWorkspaceView(StudyWorkspace model, boolean publications) {
        super(16);
        this.model = model;
        setMaxWidth(960);
        getChildren().add(new VBox(4,
            label(publications ? "Publicações" : "Comunidades", "page-title"),
            label(publications ? "Organize seus rascunhos pessoais."
                : "Explore temas para seus estudos e projetos.", "page-lead")));
        var notice = new VBox(7, RegorUi.badge("ESPAÇO PESSOAL", "pill-rose"),
            label("Este espaço é local e temporário. Não há grupos compartilhados ou publicação para outras contas. Rascunhos são apagados ao sair da sessão.", "page-lead"));
        notice.getStyleClass().add("profile-form");
        getChildren().add(notice);

        topics.getItems().setAll(StudyWorkspace.Topic.values());
        topics.getSelectionModel().selectFirst();
        if (!publications) {
            var choices = new FlowPane(10, 10);
            for (var topic : StudyWorkspace.Topic.values()) {
                var choose = button(topic.toString(), () -> {
                    topics.setValue(topic);
                    body.requestFocus();
                }, "secondary-button");
                choices.getChildren().add(choose);
            }
            var catalog = new VBox(10, label("Temas de estudo", "section-title"), choices);
            catalog.getStyleClass().add("profile-form");
            getChildren().add(catalog);
        }
        body.setPromptText("Escreva uma ideia ou anotação de estudo...");
        body.setWrapText(true);
        body.setPrefRowCount(5);
        var count = label("0 / 1000", "profile-count");
        body.textProperty().addListener((obs, old, value) ->
            count.setText(value.codePointCount(0, value.length()) + " / 1000"));
        var save = button("Salvar rascunho", this::save, "profile-save");
        var reset = button("Novo rascunho", () -> { reset(); status.setText(""); }, "secondary-button");
        var actions = new FlowPane(10, 8, save, reset, count);
        actions.setAlignment(Pos.CENTER_LEFT);
        var editor = new VBox(10, label("Rascunho pessoal", "section-title"), topics, body, actions, status);
        editor.getStyleClass().add("profile-form");
        getChildren().addAll(editor, label("Meus rascunhos", "section-title"), saved);
        render();
    }

    private void save() {
        try {
            model.save(editing, topics.getValue(), body.getText());
            reset();
            status.setText("Rascunho salvo nesta sessão.");
            render();
        } catch (IllegalArgumentException ex) {
            status.setText(ex.getMessage());
        }
    }

    private void reset() {
        editing = null;
        body.clear();
    }

    private void render() {
        saved.getChildren().clear();
        if (model.drafts().isEmpty()) {
            saved.getChildren().add(label("Nenhum rascunho salvo.", "page-lead"));
            return;
        }
        for (var draft : model.drafts()) {
            var edit = button("Editar", () -> {
                editing = draft.id();
                topics.setValue(draft.topic());
                body.setText(draft.body());
                status.setText("Editando rascunho.");
                body.requestFocus();
            }, "secondary-button");
            var delete = button("Excluir", () -> {
                model.remove(draft.id());
                if (draft.id().equals(editing)) reset();
                status.setText("Rascunho excluído.");
                render();
            }, "secondary-button");
            var card = new VBox(8, label(draft.topic().toString(), "section-title"),
                label(draft.body(), "page-lead"), new HBox(8, edit, delete));
            card.getStyleClass().add("profile-form");
            saved.getChildren().add(card);
        }
    }

    private static Button button(String text, Runnable action, String style) {
        var button = new Button(text);
        button.getStyleClass().add(style);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static Label label(String text, String style) {
        var label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }
}
