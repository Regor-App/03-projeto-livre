package app.regor.desktop;

import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

final class FriendCard {
    private FriendCard() {}

    static VBox create(SupabaseFriends friends, SupabaseFriends.Person person, Runnable refresh) {
        return create(friends, person, refresh, true);
    }

    static VBox create(SupabaseFriends friends, SupabaseFriends.Person person, Runnable refresh, boolean friendshipActions) {
        return create(friends, person, refresh, friendshipActions, null);
    }

    static VBox create(SupabaseFriends friends, SupabaseFriends.Person person, Runnable refresh,
            boolean friendshipActions, Runnable openMessages) {
        var name = new Label(person.displayName());
        name.getStyleClass().add("discover-name");
        name.setWrapText(true);

        String relationship = switch (person.state()) {
            case NONE -> "";
            case INCOMING -> "Solicitação recebida";
            case OUTGOING -> "Solicitação enviada";
            case FRIEND -> "Amigo";
            case UNAVAILABLE -> "Solicitação indisponível";
            case BLOCKED -> "Bloqueado";
        };
        String pillVariant = switch (person.state()) {
            case FRIEND -> "pill-success";
            case INCOMING -> "pill-rose";
            case OUTGOING -> "pill-warning";
            case BLOCKED -> "pill-danger";
            default -> "pill-neutral";
        };

        var titleRow = new FlowPane(8, 6, name);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        if (!relationship.isBlank()) {
            titleRow.getChildren().add(RegorUi.badge(relationship, pillVariant));
        }

        var textBox = new VBox(5, titleRow);
        HBox.setHgrow(textBox, Priority.ALWAYS);
        if (!person.bio().isBlank()) {
            var bio = new Label(person.bio());
            bio.setWrapText(true);
            bio.getStyleClass().add("discover-bio");
            textBox.getChildren().add(bio);
        }

        var top = new HBox(14, RegorUi.avatar(person.displayName(), 48), textBox);
        top.setAlignment(Pos.TOP_LEFT);

        var card = new VBox(14, top);
        card.getStyleClass().add("discover-card");

        var actions = new FlowPane(8, 8);
        var status = new InlineStatus();
        if (person.state() == SupabaseFriends.State.FRIEND && openMessages != null) {
            var message = new Button("Enviar mensagem");
            message.getStyleClass().add("profile-save");
            message.setAccessibleText("Enviar mensagem para " + person.displayName());
            message.setOnAction(event -> openMessages.run());
            actions.getChildren().add(message);
        }
        for (var action : friendshipActions ? person.state().actions() : java.util.List.<SupabaseFriends.Action>of()) {
            var button = new Button(switch (action) {
                case REQUEST -> "Adicionar amigo";
                case ACCEPT -> "Aceitar solicitação";
                case DECLINE -> "Recusar";
                case CANCEL -> "Cancelar solicitação";
                case REMOVE -> "Remover amizade";
            });
            button.getStyleClass().add(action == SupabaseFriends.Action.REQUEST
                || action == SupabaseFriends.Action.ACCEPT ? "profile-save" : "secondary-button");
            button.setAccessibleText(button.getText() + ": " + person.displayName());
            button.setOnAction(event -> {
                actions.setDisable(true);
                status.loading("Salvando…");
                friends.act(person.id(), action).whenComplete((unused, error) -> Platform.runLater(() -> {
                    if (error == null) {
                        refresh.run();
                    } else {
                        actions.setDisable(false);
                        status.error(message(error));
                    }
                }));
            });
            actions.getChildren().add(button);
        }
        var blocked = person.state() == SupabaseFriends.State.BLOCKED;
        var block = new Button(blocked ? "Desbloquear" : "Bloquear");
        block.getStyleClass().add("secondary-button");
        block.setAccessibleText(block.getText() + ": " + person.displayName());
        block.setOnAction(event -> {
            var confirm = new Alert(Alert.AlertType.CONFIRMATION);
            var owner = card.getScene().getWindow();
            confirm.initOwner(owner);
            RegorDialogs.style(confirm, owner);
            confirm.setTitle(blocked ? "Desbloquear usuário" : "Bloquear usuário");
            confirm.setHeaderText((blocked ? "Desbloquear " : "Bloquear ") + person.displayName() + "?");
            confirm.setContentText(blocked
                ? "A amizade anterior não será restaurada automaticamente."
                : "A amizade e as solicitações serão removidas. Vocês não aparecerão em Descobrir um para o outro.");
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
            actions.setDisable(true);
            status.loading("Salvando…");
            friends.block(person.id(), !blocked).whenComplete((unused, error) -> Platform.runLater(() -> {
                if (error == null) refresh.run();
                else {
                    actions.setDisable(false);
                    status.error(message(error));
                }
            }));
        });
        var report = new Button("Denunciar");
        report.getStyleClass().add("secondary-button");
        report.setAccessibleText("Denunciar: " + person.displayName());
        report.setOnAction(event -> {
            var dialog = new ChoiceDialog<>(SupabaseFriends.Reason.HARASSMENT, SupabaseFriends.Reason.values());
            var owner = card.getScene().getWindow();
            dialog.initOwner(owner);
            RegorDialogs.style(dialog, owner);
            dialog.setTitle("Denunciar perfil");
            dialog.setHeaderText("Denunciar " + person.displayName());
            dialog.setContentText("Motivo da denúncia:");
            dialog.showAndWait().ifPresent(reason -> {
                actions.setDisable(true);
                status.loading("Enviando denúncia…");
                friends.report(person.id(), reason).whenComplete((unused, error) -> Platform.runLater(() -> {
                    actions.setDisable(false);
                    if (error == null) {
                        report.setDisable(true);
                        status.success("Denúncia registrada para revisão. Você também pode bloquear o perfil.");
                    } else status.error(message(error));
                }));
            });
        });
        actions.getChildren().addAll(block, report);
        card.getChildren().addAll(actions, status);
        return card;
    }

    static String message(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
        return error instanceof IllegalStateException ? error.getMessage()
            : "Confira sua conexão e tente novamente.";
    }
}
