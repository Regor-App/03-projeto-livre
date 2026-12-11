package app.regor.desktop;

import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

final class FriendCard {
    private FriendCard() {}

    static VBox create(SupabaseFriends friends, SupabaseFriends.Person person, Runnable refresh) {
        var name = new Label(person.displayName());
        name.getStyleClass().add("discover-name");
        name.setWrapText(true);
        var card = new VBox(8, name);
        card.getStyleClass().add("discover-card");
        if (!person.bio().isBlank()) {
            var bio = new Label(person.bio());
            bio.setWrapText(true);
            bio.getStyleClass().add("discover-bio");
            card.getChildren().add(bio);
        }
        String relationship = switch (person.state()) {
            case NONE -> "";
            case INCOMING -> "Solicitação recebida";
            case OUTGOING -> "Solicitação enviada";
            case FRIEND -> "Amigos";
            case UNAVAILABLE -> "Solicitação indisponível";
        };
        if (!relationship.isBlank()) {
            var label = new Label(relationship);
            label.getStyleClass().add("discover-bio");
            card.getChildren().add(label);
        }
        var actions = new FlowPane(8, 8);
        var status = new InlineStatus();
        for (var action : person.state().actions()) {
            var button = new Button(switch (action) {
                case REQUEST -> "Adicionar amigo";
                case ACCEPT -> "Aceitar";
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
        if (!actions.getChildren().isEmpty()) card.getChildren().addAll(actions, status);
        return card;
    }

    static String message(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
        return error instanceof IllegalStateException ? error.getMessage()
            : "Confira sua conexão e tente novamente.";
    }
}
