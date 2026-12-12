package app.regor.desktop;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

final class FriendsView extends VBox {
    private static final String FRIENDS_ICON = "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18 M14 3 Q20 6 14 9 M16 12 Q20 14 20 18";
    private final SupabaseFriends friends;
    private final java.util.function.Consumer<java.util.UUID> openMessages;
    private final VBox results = new VBox(14);
    private final InlineStatus status = new InlineStatus();
    private final Button refreshButton = new Button("Atualizar");
    private long generation;
    private List<SupabaseFriends.Person> loaded = List.of();
    private SupabaseFriends.State active = SupabaseFriends.State.FRIEND;
    private final Map<SupabaseFriends.State, ToggleButton> tabs = new LinkedHashMap<>();

    FriendsView(SupabaseFriends friends, java.util.function.Consumer<java.util.UUID> openMessages) {
        super(16);
        this.friends = friends;
        this.openMessages = openMessages;
        setMaxWidth(1040);
        VBox.setVgrow(this, Priority.ALWAYS);
        var title = new Label("Amigos");
        title.getStyleClass().add("page-title");
        var space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(event -> refresh());
        var heading = new HBox(10, title, space, refreshButton);
        heading.setAlignment(Pos.CENTER_LEFT);
        var subtitle = new Label("Gerencie amizades ativas, solicitações e bloqueios. Para adicionar alguém, explore Descobrir.");
        subtitle.getStyleClass().add("page-lead");
        subtitle.setWrapText(true);

        var scroll = new ScrollPane(results);
        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        var filters = new FlowPane(8, 8);
        var group = new ToggleGroup();
        for (var state : List.of(SupabaseFriends.State.FRIEND, SupabaseFriends.State.INCOMING,
                SupabaseFriends.State.OUTGOING, SupabaseFriends.State.BLOCKED)) {
            var tab = new ToggleButton(tabName(state));
            tab.getStyleClass().add("section-tab");
            tab.setToggleGroup(group);
            tab.setOnAction(event -> { active = state; tab.setSelected(true); render(); });
            tabs.put(state, tab);
            filters.getChildren().add(tab);
        }
        tabs.get(active).setSelected(true);
        getChildren().addAll(new VBox(4, heading, subtitle), filters, status, scroll);
        refresh();
    }

    private void refresh() {
        long load = ++generation;
        refreshButton.setDisable(true);
        results.getChildren().clear();
        loaded = List.of();
        tabs.values().forEach(tab -> tab.setDisable(true));
        status.loading("Carregando amizades…");
        friends.connections().thenCombine(friends.blocked(), (connections, blocked) -> {
            var all = new java.util.ArrayList<>(connections);
            all.addAll(blocked);
            return all;
        }).whenComplete((people, error) -> Platform.runLater(() -> {
            if (load != generation) return;
            refreshButton.setDisable(false);
            tabs.values().forEach(tab -> tab.setDisable(error != null));
            if (error != null) {
                status.error(FriendCard.message(error));
                return;
            }
            status.clear();
            loaded = List.copyOf(people);
            render();
        }));
    }

    private static String tabName(SupabaseFriends.State state) {
        return switch (state) {
            case FRIEND -> "Amigos";
            case INCOMING -> "Recebidas";
            case OUTGOING -> "Enviadas";
            case BLOCKED -> "Bloqueados";
            default -> "Outros";
        };
    }

    private void render() {
        results.getChildren().clear();
        tabs.forEach((state, tab) -> tab.setText(tabName(state) + " · " + loaded.stream()
            .filter(person -> person.state() == state).count()));
        section(tabName(active), active, loaded);
    }

    private void section(String title, SupabaseFriends.State state, List<SupabaseFriends.Person> people) {
        var group = people.stream().filter(person -> person.state() == state).toList();
        var section = new VBox(12);
        if (group.isEmpty()) {
            String emptyTitle = switch (state) {
                case FRIEND -> "Nenhuma amizade ativa";
                case INCOMING -> "Nenhuma solicitação recebida";
                case OUTGOING -> "Nenhuma solicitação enviada";
                case BLOCKED -> "Nenhuma conta bloqueada";
                default -> "Nenhum registro";
            };
            String emptyLead = switch (state) {
                case FRIEND -> "Abra a aba Descobrir para conhecer perfis visíveis e enviar solicitações.";
                case INCOMING -> "Novos pedidos de amizade enviados para você aparecerão aqui.";
                case OUTGOING -> "Solicitações que ainda aguardam resposta ficam listadas nesta aba.";
                case BLOCKED -> "Contas bloqueadas não podem interagir nem ver seu perfil em Descobrir.";
                default -> "";
            };
            section.getChildren().add(RegorUi.emptyState(FRIENDS_ICON, emptyTitle, emptyLead));
        } else {
            var label = new Label(title + " (" + group.size() + ")");
            label.getStyleClass().add("section-title");
            section.getChildren().add(label);
            for (var person : group) {
                section.getChildren().add(FriendCard.create(friends, person, this::refresh, true,
                    () -> openMessages.accept(person.id())));
            }
        }
        results.getChildren().add(section);
    }
}
