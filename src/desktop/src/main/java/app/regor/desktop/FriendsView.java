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
    private List<SupabaseFriends.Person> loaded = List.of();
    private SupabaseFriends.State active = SupabaseFriends.State.FRIEND;
    private final java.util.Map<SupabaseFriends.State,javafx.scene.control.ToggleButton> tabs = new java.util.LinkedHashMap<>();

    FriendsView(SupabaseFriends friends) {
        super(16);
        this.friends = friends;
        setMaxWidth(1000);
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
        var filters = new javafx.scene.layout.FlowPane(8,8);
        var group = new javafx.scene.control.ToggleGroup();
        for (var state : List.of(SupabaseFriends.State.FRIEND,SupabaseFriends.State.INCOMING,
                SupabaseFriends.State.OUTGOING,SupabaseFriends.State.BLOCKED)) {
            var tab = new javafx.scene.control.ToggleButton(tabName(state));
            tab.getStyleClass().add("section-tab");
            tab.setToggleGroup(group);
            tab.setOnAction(event -> { active=state; tab.setSelected(true); render(); });
            tabs.put(state,tab);
            filters.getChildren().add(tab);
        }
        tabs.get(active).setSelected(true);
        getChildren().addAll(heading, subtitle, filters, status, scroll);
        refresh();
    }

    private void refresh() {
        long load = ++generation;
        refreshButton.setDisable(true);
        results.getChildren().clear();
        loaded = List.of();
        tabs.values().forEach(tab->tab.setDisable(true));
        status.loading("Carregando amizades…");
        friends.connections().thenCombine(friends.blocked(), (connections, blocked) -> {
            var all = new java.util.ArrayList<>(connections);
            all.addAll(blocked);
            return all;
        }).whenComplete((people, error) -> Platform.runLater(() -> {
            if (load != generation) return;
            refreshButton.setDisable(false);
            tabs.values().forEach(tab->tab.setDisable(error != null));
            if (error != null) {
                status.error(FriendCard.message(error));
                return;
            }
            status.info(people.isEmpty() ? "Nenhuma amizade ou solicitação no momento." : "Amizades e solicitações atualizadas.");
            loaded = List.copyOf(people);
            render();
        }));
    }

    private static String tabName(SupabaseFriends.State state) {
        return switch(state) {
            case FRIEND -> "Amigos";
            case INCOMING -> "Recebidas";
            case OUTGOING -> "Enviadas";
            case BLOCKED -> "Bloqueados";
            default -> "Outros";
        };
    }

    private void render() {
        results.getChildren().clear();
        tabs.forEach((state,tab)->tab.setText(tabName(state)+" · "+loaded.stream()
            .filter(person->person.state()==state).count()));
        section(tabName(active),active,loaded);
    }

    private void section(String title, SupabaseFriends.State state, List<SupabaseFriends.Person> people) {
        var group = people.stream().filter(person -> person.state() == state).toList();
        var label = new Label(title + " (" + group.size() + ")");
        label.getStyleClass().add("section-title");
        var section = new VBox(8, label);
        if (group.isEmpty()) {
            var empty = new Label("Nenhum registro.");
            empty.getStyleClass().add("page-lead");
            var placeholder = new VBox(10, empty);
            placeholder.getStyleClass().add("empty-panel");
            section.getChildren().add(placeholder);
        } else {
            for (var person : group) section.getChildren().add(FriendCard.create(friends, person, this::refresh));
        }
        results.getChildren().add(section);
    }
}
