package app.regor.desktop;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

final class DiscoverView extends VBox {
    private final SupabaseFriends friends;
    private long generation;
    private final TextField search = new TextField();
    private final Button find = new Button("Buscar");
    private final InlineStatus status = new InlineStatus();
    private final Button clear = new Button("Limpar");
    private final VBox results = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(results);

    DiscoverView(SupabaseFriends friends) {
        super(16);
        this.friends = friends;
        setMaxWidth(660);
        VBox.setVgrow(this, Priority.ALWAYS);

        var title = new Label("Descobrir");
        title.getStyleClass().add("page-title");
        search.setPromptText("Buscar pelo nome de exibição");
        search.setAccessibleText("Nome de exibição");
        HBox.setHgrow(search, Priority.ALWAYS);
        var searchBar = new HBox(8, search, find, clear);
        clear.getStyleClass().add("secondary-button");
        clear.setOnAction(event -> {
            search.clear();
            findProfiles();
        });
        searchBar.setAlignment(Pos.CENTER_LEFT);
        find.getStyleClass().add("profile-save");
        find.setOnAction(event -> findProfiles());
        search.setOnAction(event -> findProfiles());

        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.managedProperty().bind(scroll.visibleProperty());
        scroll.visibleProperty().bind(Bindings.isNotEmpty(results.getChildren()));
        VBox.setVgrow(scroll, Priority.ALWAYS);
        var subtitle = new Label("Encontre perfis visíveis e envie solicitações. Você pode gerenciar sua visibilidade em Meu perfil.");
        subtitle.getStyleClass().add("page-lead");
        subtitle.setWrapText(true);
        getChildren().addAll(title, subtitle, searchBar, status, scroll);
        findProfiles();
    }

    private void findProfiles() {
        long load = ++generation;
        String query = search.getText().strip();
        results.getChildren().clear();
        if (query.codePointCount(0, query.length()) > SupabaseProfiles.MAX_NAME_LENGTH) {
            status.error("Busque por um nome com até 60 caracteres.");
            return;
        }
        find.setDisable(true);
        clear.setDisable(true);
        search.setDisable(true);
        find.setText("Buscando…");
        status.loading("Carregando resultados…");
        friends.search(query).whenComplete((found, error) -> Platform.runLater(() -> {
            if (load != generation) return;
            find.setDisable(false);
            clear.setDisable(false);
            search.setDisable(false);
            find.setText("Buscar");
            if (error != null) {
                status.error(FriendCard.message(error));
                return;
            }
            if (found.isEmpty()) {
                status.info(query.isEmpty()
                    ? "Ainda não há outros perfis disponíveis em Descobrir."
                    : "Nenhum perfil encontrado. Tente outro nome.");
                return;
            }
            status.info(found.size() == 1 ? "1 perfil encontrado" : found.size() + " perfis encontrados");
            for (var profile : found) {
                results.getChildren().add(FriendCard.create(friends, profile, this::findProfiles));
            }
            scroll.setVvalue(0);
        }));
    }

}
