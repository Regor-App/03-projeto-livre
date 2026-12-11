package app.regor.desktop;

import java.util.List;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

final class FriendsView extends VBox {
    private final SupabaseFriends friends;
    private final VBox results = new VBox(18);
    private final InlineStatus status = new InlineStatus();
    private final Button refreshButton = new Button("Atualizar");
    private long generation;

    FriendsView(SupabaseFriends friends) {
        super(16);
        this.friends = friends;
        setMaxWidth(660);
        VBox.setVgrow(this, Priority.ALWAYS);
        var title = new Label("Amigos");
        title.getStyleClass().add("page-title");
        var space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(event -> refresh());
        var heading = new HBox(8, title, space, refreshButton);
        heading.setAlignment(Pos.CENTER_LEFT);
        var subtitle = new Label("Gerencie amizades, solicitações e bloqueios. Para adicionar alguém, abra Descobrir.");
        subtitle.getStyleClass().add("page-lead");
        subtitle.setWrapText(true);
        var scroll = new ScrollPane(results);
        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(heading, subtitle, status, scroll);
        refresh();
    }

    private void refresh() {
        long load = ++generation;
        refreshButton.setDisable(true);
        results.getChildren().clear();
        status.loading("Carregando amizades…");
        friends.connections().thenCombine(friends.blocked(), (connections, blocked) -> {
            var all = new java.util.ArrayList<>(connections);
            all.addAll(blocked);
            return all;
        }).whenComplete((people, error) -> Platform.runLater(() -> {
            if (load != generation) return;
            refreshButton.setDisable(false);
            if (error != null) {
                status.error(FriendCard.message(error));
                return;
            }
            status.info(people.isEmpty() ? "Nenhuma amizade ou solicitação no momento." : "Amizades e solicitações atualizadas.");
            section("Recebidas", SupabaseFriends.State.INCOMING, people);
            section("Enviadas", SupabaseFriends.State.OUTGOING, people);
            section("Meus amigos", SupabaseFriends.State.FRIEND, people);
            section("Usuários bloqueados", SupabaseFriends.State.BLOCKED, people);
        }));
    }

    private void section(String title, SupabaseFriends.State state, List<SupabaseFriends.Person> people) {
        var group = people.stream().filter(person -> person.state() == state).toList();
        var label = new Label(title + " (" + group.size() + ")");
        label.getStyleClass().add("section-title");
        var section = new VBox(8, label);
        if (group.isEmpty()) {
            var empty = new Label("Nenhum registro.");
            empty.getStyleClass().add("page-lead");
            section.getChildren().add(empty);
        } else {
            for (var person : group) section.getChildren().add(FriendCard.create(friends, person, this::refresh));
        }
        results.getChildren().add(section);
    }
}
