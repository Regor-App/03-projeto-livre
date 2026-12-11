package app.regor.desktop;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

final class CommunitiesView extends VBox {
    private final SupabaseCommunities api;
    private final VBox catalog = new VBox(12);
    private final VBox notices = new VBox(10);
    private final InlineStatus status = new InlineStatus();
    private final TextField search = new TextField();
    private final CheckBox joinedOnly = new CheckBox("Minhas comunidades");
    private final Button refresh = new Button("Atualizar");
    private final Button create = new Button("Criar comunidade");
    private final Button submissions = new Button("Minhas solicitações");
    private List<SupabaseCommunities.Community> items = List.of();
    private boolean busy;
    private String selected;

    CommunitiesView(SupabaseCommunities api) {
        super(18);
        this.api = api;
        setMaxWidth(960);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        refresh.getStyleClass().add("secondary-button");
        refresh.setOnAction(e -> reload());
        create.getStyleClass().add("profile-save");
        create.setOnAction(e -> compose(null));
        submissions.getStyleClass().add("secondary-button");
        submissions.setOnAction(e -> showSubmissions());
        var heading = new HBox(12, label("Comunidades", "page-title"), spacer, refresh);
        heading.setAlignment(Pos.CENTER_LEFT);
        search.setPromptText("Buscar por tema...");
        search.setPrefColumnCount(24);
        search.textProperty().addListener((obs, old, value) -> render());
        joinedOnly.selectedProperty().addListener((obs, old, value) -> render());
        var filters = new FlowPane(12, 10, search, joinedOnly, create, submissions);
        filters.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(new VBox(6, heading, label("Espaços de estudo compartilhados. Crie comunidades e envie avisos para revisão.", "page-lead")),
            filters, status, catalog, notices);
        reload();
    }

    private void busy(boolean value) {
        busy = value;
        refresh.setDisable(value);
        create.setDisable(value);
        submissions.setDisable(value);
        catalog.setDisable(value);
        search.setDisable(value);
        joinedOnly.setDisable(value);
        notices.setDisable(value);
    }

    private void reload() {
        if (busy) return;
        busy(true);
        notices.getChildren().clear();
        status.loading("Carregando comunidades…");
        api.list().whenComplete((result, error) -> Platform.runLater(() -> {
            busy(false);
            if (error != null) {
                items = List.of();
                selected = null;
                render();
                status.error("Não foi possível carregar as comunidades. Tente atualizar.");
                return;
            }
            items = result;
            status.clear();
            render();
            items.stream().filter(item -> item.joined() && item.slug().equals(selected))
                .findFirst().ifPresentOrElse(this::open, () -> selected = null);
        }));
    }

    private void render() {
        catalog.getChildren().clear();
        String filter = search.getText().strip().toLowerCase(java.util.Locale.ROOT);
        for (var item : items) {
            if (joinedOnly.isSelected() && !item.joined()) continue;
            if (!(item.title() + " " + item.description()).toLowerCase(java.util.Locale.ROOT).contains(filter)) continue;
            var action = button(item.joined() ? "Sair" : "Participar", () -> change(item),
                item.joined() ? "secondary-button" : "profile-save");
            var controls = new FlowPane(8, 8, action);
            if (item.joined()) controls.getChildren().addAll(button("Ver avisos", () -> open(item), "secondary-button"),
                button("Publicar aviso", () -> compose(item), "secondary-button"));
            var header = new HBox(10, label(item.title(), "section-title"));
            header.setAlignment(Pos.CENTER_LEFT);
            if (item.joined()) header.getChildren().add(RegorUi.badge("PARTICIPANDO", "pill-rose"));
            var card = new VBox(10, header, label(item.description(), "page-lead"), controls);
            card.getStyleClass().add("profile-form");
            catalog.getChildren().add(card);
        }
        if (catalog.getChildren().isEmpty()) catalog.getChildren().add(label("Nenhuma comunidade encontrada.", "page-lead"));
    }

    private void change(SupabaseCommunities.Community item) {
        if (busy) return;
        busy(true);
        notices.getChildren().clear();
        status.loading("Atualizando participação…");
        api.membership(item.slug(), !item.joined()).whenComplete((unused, error) -> Platform.runLater(() -> {
            busy(false);
            if (error != null) {
                status.error("Não foi possível atualizar sua participação.");
                return;
            }
            selected = item.joined() ? null : item.slug();
            reload();
        }));
    }

    private void open(SupabaseCommunities.Community item) {
        if (busy || !item.joined()) return;
        selected = item.slug();
        notices.getChildren().clear();
        busy(true);
        status.loading("Carregando avisos…");
        api.feed(item.slug()).whenComplete((result, error) -> Platform.runLater(() -> {
            busy(false);
            if (error != null) {
                status.error("Não foi possível carregar os avisos.");
                return;
            }
            status.clear();
            notices.getChildren().add(label("Avisos · " + item.title(), "section-title"));
            if (result.isEmpty()) notices.getChildren().add(label("Nenhum aviso disponível.", "page-lead"));
            for (var notice : result) {
                var card = new VBox(8, label(notice.title(), "section-title"), label(notice.body(), "page-lead"),
                    label(notice.publishedAt().atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")), "profile-count"));
                card.getStyleClass().add("profile-form");
                notices.getChildren().add(card);
            }
        }));
    }

    private void compose(SupabaseCommunities.Community community) {
        if (busy) return;
        boolean creating = community == null;
        var dialog = new Dialog<ButtonType>();
        dialog.setTitle(creating ? "Criar comunidade" : "Publicar aviso");
        dialog.setHeaderText(creating ? "Novo espaço de estudo" : community.title());
        dialog.initOwner(getScene().getWindow());
        RegorDialogs.style(dialog, getScene().getWindow());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        var title = new TextField();
        title.setPromptText("Título (até 80 caracteres)");
        var body = new TextArea();
        body.setPromptText(creating ? "Descrição da comunidade" : "Escreva seu aviso");
        body.setWrapText(true);
        body.setPrefRowCount(5);
        int max = creating ? 500 : 2000;
        var count = label("0 / " + max, "profile-count");
        var ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        Runnable validate = () -> {
            int n = body.getText().strip().codePointCount(0, body.getText().strip().length());
            int t = title.getText().strip().codePointCount(0, title.getText().strip().length());
            count.setText(n + " / " + max);
            ok.setDisable(t < 1 || t > 80 || n < 1 || n > max);
        };
        title.textProperty().addListener((o, old, value) -> validate.run());
        body.textProperty().addListener((o, old, value) -> validate.run());
        validate.run();
        dialog.getDialogPane().setContent(new VBox(10, title, body, count,
            label("O conteúdo será analisado antes de aparecer para os membros. Não inclua dados pessoais.", "page-lead")));
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        busy(true);
        status.loading("Enviando para revisão…");
        api.submit(creating ? "community" : "notice", creating ? null : community.slug(),
            title.getText().strip(), body.getText().strip()).whenComplete((unused, error) -> Platform.runLater(() -> {
                busy(false);
                if (error != null) {
                    status.error("Não foi possível enviar. Verifique sua participação e o limite diário.");
                    return;
                }
                showSubmissions();
            }));
    }

    private void showSubmissions() {
        if (busy) return;
        selected = null;
        notices.getChildren().clear();
        busy(true);
        status.loading("Carregando solicitações…");
        api.submissions().whenComplete((result, error) -> Platform.runLater(() -> {
            busy(false);
            if (error != null) {
                status.error("Não foi possível carregar suas solicitações.");
                return;
            }
            status.clear();
            notices.getChildren().add(label("Minhas solicitações", "section-title"));
            if (result.isEmpty()) notices.getChildren().add(label("Nenhuma solicitação enviada.", "page-lead"));
            for (var item : result) {
                String state = switch (item.status()) {
                    case "approved" -> "APROVADA";
                    case "rejected" -> "RECUSADA";
                    default -> "EM REVISÃO";
                };
                var card = new VBox(8, label(item.title(), "section-title"),
                    label(item.kind().equals("community") ? "Criação de comunidade" : "Publicação de aviso", "page-lead"),
                    RegorUi.badge(state, "pill-rose"));
                card.getStyleClass().add("profile-form");
                notices.getChildren().add(card);
            }
        }));
    }

    private static Button button(String text, Runnable action, String style) {
        var button = new Button(text);
        button.getStyleClass().add(style);
        button.setOnAction(e -> action.run());
        return button;
    }

    private static Label label(String text, String style) {
        var label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }
}
