package app.regor.desktop;

import java.io.ByteArrayInputStream;
import java.util.List;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

final class DiscoverView extends VBox {
    private static final String SEARCH_ICON = "M8 2 A6 6 0 1 0 8 14 A6 6 0 1 0 8 2 M12.5 12.5 L18 18";
    private final SupabaseFriends friends;
    private final SupabaseDiscovery discovery;
    private final TextField search = new TextField();
    private final Button find = new Button("Buscar");
    private final Button reset = new Button("Rever ignorados");
    private final InlineStatus status = new InlineStatus();
    private final VBox results = new VBox(14);
    private long generation;
    private boolean busy;
    private double dragStart;
    private SupabaseFriends.Person current;
    private List<SupabaseDiscovery.Photo> photos = List.of();
    private int photoIndex;
    private final ImageView image = new ImageView();
    private final Label placeholderText = new Label("Sem foto compartilhada");
    private final VBox placeholderBox;
    private final Label progress = new Label();
    private final Button previous = new Button("‹");
    private final Button next = new Button("›");
    private final Button like = new Button("Adicionar amigo");
    private final Button ignore = new Button("Ignorar");
    private final StackPane photoFrame;
    private final Label decision = new Label();

    DiscoverView(SupabaseFriends friends, SupabaseDiscovery discovery) {
        super(16);
        this.friends = friends;
        this.discovery = discovery;
        setMaxWidth(760);
        VBox.setVgrow(this, Priority.ALWAYS);

        var title = new Label("Descobrir");
        title.getStyleClass().add("page-title");
        var lead = new Label("Conheça perfis visíveis, deslize o cartão ou use os botões para enviar solicitações de amizade.");
        lead.getStyleClass().add("page-lead");
        lead.setWrapText(true);

        search.setPromptText("Buscar pelo nome de exibição…");
        HBox.setHgrow(search, Priority.ALWAYS);
        find.getStyleClass().add("profile-save");
        find.setGraphic(RegorUi.icon(SEARCH_ICON));
        reset.getStyleClass().add("secondary-button");
        find.setOnAction(event -> load());
        search.setOnAction(event -> load());
        reset.setOnAction(event -> {
            if (busy) return;
            setBusy(true);
            discovery.reset().whenComplete((unused, error) -> Platform.runLater(() -> {
                setBusy(false);
                if (error == null) load(); else status.error(FriendCard.message(error));
            }));
        });

        var toolbar = new HBox(10, search, find, reset);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("toolbar-card");

        placeholderText.getStyleClass().add("page-lead");
        placeholderBox = new VBox(10,
            RegorUi.iconBox("M2 3 H18 V17 H2 Z M5 14 L9 9 L12 12 L14 10 L18 15 M7 7 H7.2", 48),
            placeholderText);
        placeholderBox.setAlignment(Pos.CENTER);
        placeholderBox.setMouseTransparent(true);

        photoFrame = new StackPane(placeholderBox, image);
        image.setPreserveRatio(true);
        image.setFitHeight(340);
        image.fitWidthProperty().bind(photoFrame.widthProperty());
        image.setMouseTransparent(true);

        progress.getStyleClass().add("photo-counter-pill");
        progress.setMouseTransparent(true);
        StackPane.setAlignment(progress, Pos.TOP_RIGHT);
        StackPane.setMargin(progress, new Insets(14));

        decision.setMouseTransparent(true);
        decision.getStyleClass().add("swipe-decision");
        decision.managedProperty().bind(decision.visibleProperty());
        decision.visibleProperty().bind(decision.textProperty().isNotEmpty());
        StackPane.setAlignment(decision, Pos.TOP_LEFT);
        StackPane.setMargin(decision, new Insets(14));

        photoFrame.getChildren().addAll(progress, decision);
        photoFrame.getStyleClass().add("swipe-photo");
        photoFrame.setMinHeight(340);
        photoFrame.setPrefHeight(340);
        photoFrame.setMaxHeight(340);

        previous.getStyleClass().addAll("secondary-button", "compact-action");
        next.getStyleClass().addAll("secondary-button", "compact-action");
        previous.setAccessibleText("Foto anterior");
        next.setAccessibleText("Próxima foto");
        previous.setOnAction(event -> showPhoto(photoIndex - 1));
        next.setOnAction(event -> showPhoto(photoIndex + 1));

        like.getStyleClass().add("profile-save");
        like.setGraphic(RegorUi.icon("M10 17 L3.5 10.8 A4.2 4.2 0 0 1 10 5.3 A4.2 4.2 0 0 1 16.5 10.8 Z"));
        ignore.getStyleClass().add("secondary-button");
        ignore.setGraphic(RegorUi.icon("M5 5 L15 15 M15 5 L5 15"));
        like.setOnAction(event -> decide(true));
        ignore.setOnAction(event -> decide(false));

        photoFrame.setOnMousePressed(event -> {
            if (!busy && current != null) dragStart = event.getSceneX();
        });
        photoFrame.setOnMouseDragged(event -> {
            if (busy || current == null) return;
            double distance = event.getSceneX() - dragStart;
            photoFrame.setTranslateX(Math.max(-120, Math.min(120, distance)));
            decision.setText(Math.abs(distance) < 35 ? "" : distance > 0 ? "ADICIONAR" : "IGNORAR");
        });
        photoFrame.setOnMouseReleased(event -> {
            if (busy || current == null) return;
            double distance = event.getSceneX() - dragStart;
            decision.setText("");
            switch (SwipeDecision.from(distance)) {
                case LIKE -> decide(true);
                case IGNORE -> decide(false);
                case NONE -> resetPosition();
            }
        });

        var scroll = new ScrollPane(results);
        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        getChildren().addAll(new VBox(4, title, lead), toolbar, status, scroll);
        load();
    }

    private void resetPosition() {
        var animation = new TranslateTransition(Duration.millis(140), photoFrame);
        animation.setToX(0);
        animation.play();
    }

    private void setBusy(boolean value) {
        busy = value;
        find.setDisable(value);
        reset.setDisable(value);
        search.setDisable(value);
        like.setDisable(value);
        ignore.setDisable(value);
        results.setDisable(value);
    }

    private void load() {
        if (busy) return;
        String query = search.getText().strip();
        if (query.codePointCount(0, query.length()) > 60) {
            status.error("Busque por um nome de até 60 caracteres.");
            return;
        }
        long attempt = ++generation;
        current = null;
        results.getChildren().clear();
        setBusy(true);
        status.loading("Buscando perfis…");
        discovery.deck(query).whenComplete((people, error) -> Platform.runLater(() -> {
            if (attempt != generation) return;
            setBusy(false);
            if (error != null) { status.error(FriendCard.message(error)); return; }
            status.clear();
            if (people.isEmpty()) {
                results.getChildren().setAll(RegorUi.emptyState(SEARCH_ICON,
                    "Nenhum perfil novo por enquanto",
                    "Confira sua visibilidade em Meu Perfil ou clique em Rever ignorados para explorar novamente."));
                return;
            }
            render(people.getFirst());
        }));
    }

    private void render(SupabaseFriends.Person person) {
        current = person;
        photoFrame.setTranslateX(0);
        decision.setText("");
        photos = List.of();
        photoIndex = 0;
        image.setImage(null);
        placeholderText.setText("Carregando fotos…");
        placeholderBox.setVisible(true);
        previous.setDisable(true);
        next.setDisable(true);
        progress.setText("Fotos");

        var galleryNav = new HBox(8, previous, next);
        galleryNav.setAlignment(Pos.CENTER_RIGHT);

        var name = new Label(person.displayName());
        name.getStyleClass().add("section-title");
        name.setWrapText(true);
        var bio = new Label(person.bio().isBlank() ? "Sem bio informada." : person.bio());
        bio.getStyleClass().add("discover-bio");
        bio.setWrapText(true);

        var identityText = new VBox(4, name, bio);
        HBox.setHgrow(identityText, Priority.ALWAYS);
        var identityRow = new HBox(14, RegorUi.avatar(person.displayName(), 52), identityText, galleryNav);
        identityRow.setAlignment(Pos.CENTER_LEFT);

        var safetyCard = FriendCard.create(friends, person, this::load, false);
        // Extract only the block/report action bar & status from FriendCard so we don't nest cards
        var moderationRow = new FlowPane(10, 10, ignore, like);
        moderationRow.setAlignment(Pos.CENTER_LEFT);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        var safetyActions = new HBox(8);
        safetyActions.setAlignment(Pos.CENTER_RIGHT);
        if (safetyCard.getChildren().size() >= 2 && safetyCard.getChildren().get(1) instanceof FlowPane extra) {
            for (var child : extra.getChildren()) {
                child.getStyleClass().add("compact-action");
            }
            safetyActions.getChildren().add(extra);
        }

        var bottomBar = new HBox(12, moderationRow, spacer, safetyActions);
        bottomBar.setAlignment(Pos.CENTER_LEFT);

        var card = new VBox(16, photoFrame, identityRow, new Separator(), bottomBar);
        if (safetyCard.getChildren().size() >= 3) {
            card.getChildren().add(safetyCard.getChildren().get(2));
        }
        card.getStyleClass().add("discover-card");
        results.getChildren().setAll(card);

        long attempt = generation;
        discovery.photos(person.id()).whenComplete((found, error) -> Platform.runLater(() -> {
            if (attempt != generation || current != person) return;
            if (error != null) { placeholderText.setText("Fotos indisponíveis"); return; }
            photos = found;
            showPhoto(0);
        }));
    }

    private void showPhoto(int index) {
        image.setImage(null);
        placeholderBox.setVisible(true);
        if (photos.isEmpty()) {
            placeholderText.setText("Sem foto compartilhada");
            progress.setText("Sem fotos");
            previous.setDisable(true);
            next.setDisable(true);
            return;
        }
        photoIndex = Math.max(0, Math.min(index, photos.size() - 1));
        progress.setText((photoIndex + 1) + " / " + photos.size());
        previous.setDisable(photoIndex == 0);
        next.setDisable(photoIndex == photos.size() - 1);
        try {
            var photo = new Image(new ByteArrayInputStream(PhotoCodec.validated(photos.get(photoIndex).jpeg())), 900, 900, true, true);
            if (photo.isError()) throw new IllegalArgumentException();
            image.setImage(photo);
            placeholderBox.setVisible(false);
        } catch (Exception error) { placeholderText.setText("Foto indisponível"); }
    }

    private void decide(boolean positive) {
        if (busy || current == null) return;
        var person = current;
        long attempt = generation;
        setBusy(true);
        resetPosition();
        status.loading(positive ? "Enviando solicitação…" : "Ignorando perfil…");
        var action = positive ? friends.act(person.id(), SupabaseFriends.Action.REQUEST) : discovery.skip(person.id());
        action.whenComplete((unused, error) -> Platform.runLater(() -> {
            if (attempt != generation) return;
            setBusy(false);
            if (error == null) load(); else status.error(FriendCard.message(error));
        }));
    }
}
