package app.regor.desktop;

import java.util.concurrent.CompletionException;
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
    private final SupabaseProfiles profiles;
    private final TextField search = new TextField();
    private final Button find = new Button("Buscar");
    private final InlineStatus status = new InlineStatus();
    private final Button clear = new Button("Limpar");
    private final VBox results = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(results);

    DiscoverView(SupabaseProfiles profiles) {
        super(16);
        this.profiles = profiles;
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
        var subtitle = new Label("Pesquise perfis que optaram por aparecer nesta área.");
        subtitle.getStyleClass().add("page-lead");
        subtitle.setWrapText(true);
        getChildren().addAll(title, subtitle, searchBar, status, scroll);
        findProfiles();
    }

    private void findProfiles() {
        if (find.isDisabled()) {
            return;
        }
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
        profiles.discover(query).whenComplete((found, error) -> Platform.runLater(() -> {
            find.setDisable(false);
            clear.setDisable(false);
            search.setDisable(false);
            find.setText("Buscar");
            if (error != null) {
                Throwable cause = error instanceof CompletionException ? error.getCause() : error;
                status.error(cause instanceof IllegalStateException
                    ? cause.getMessage() : "Confira sua conexão e tente buscar novamente.");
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
                results.getChildren().add(profileCard(profile));
            }
            scroll.setVvalue(0);
        }));
    }

    private static VBox profileCard(SupabaseProfiles.DiscoveredProfile profile) {
        var name = new Label(profile.displayName());
        name.setWrapText(true);
        name.getStyleClass().add("discover-name");
        var card = new VBox(4, name);
        card.getStyleClass().add("discover-card");
        if (!profile.bio().isBlank()) {
            var bio = new Label(profile.bio());
            bio.setWrapText(true);
            bio.getStyleClass().add("discover-bio");
            card.getChildren().add(bio);
        }
        return card;
    }
}
