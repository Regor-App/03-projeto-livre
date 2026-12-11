package app.regor.desktop;

import java.io.ByteArrayInputStream;
import java.util.List;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

final class DiscoverView extends VBox {
    private final SupabaseFriends friends;
    private final SupabaseDiscovery discovery;
    private final TextField search = new TextField();
    private final Button find = new Button("Buscar");
    private final Button reset = new Button("Rever ignorados");
    private final InlineStatus status = new InlineStatus();
    private final VBox results = new VBox(12);
    private long generation;
    private boolean busy;
    private double dragStart;
    private SupabaseFriends.Person current;
    private List<SupabaseDiscovery.Photo> photos = List.of();
    private int photoIndex;
    private final ImageView image = new ImageView();
    private final Label placeholder = new Label("Sem foto compartilhada");
    private final Label progress = new Label();
    private final Button previous = new Button("‹");
    private final Button next = new Button("›");
    private final Button like = new Button("Like · adicionar amigo");
    private final Button ignore = new Button("Ignorar");
    private final StackPane photoFrame = new StackPane(placeholder, image);
    private final Label decision = new Label();

    DiscoverView(SupabaseFriends friends, SupabaseDiscovery discovery) {
        super(14);
        this.friends = friends;
        this.discovery = discovery;
        setMaxWidth(660);
        VBox.setVgrow(this, Priority.ALWAYS);
        var title = new Label("Descobrir");
        title.getStyleClass().add("page-title");
        var lead = new Label("Deslize para conhecer pessoas e enviar solicitações de amizade.");
        lead.getStyleClass().add("page-lead");
        lead.setWrapText(true);
        search.setPromptText("Buscar pelo nome de exibição");
        HBox.setHgrow(search, Priority.ALWAYS);
        find.getStyleClass().add("profile-save");
        reset.getStyleClass().add("secondary-button");
        find.setOnAction(event -> load());
        search.setOnAction(event -> load());
        reset.setOnAction(event -> {
            if (busy) return;
            setBusy(true);
            discovery.reset().whenComplete((unused,error) -> Platform.runLater(() -> {
                setBusy(false);
                if (error == null) load(); else status.error(FriendCard.message(error));
            }));
        });
        var scroll = new ScrollPane(results);
        scroll.getStyleClass().add("dashboard-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(title,lead,new HBox(8,search,find,reset),status,scroll);
        image.setPreserveRatio(true);
        image.setFitHeight(320);
        image.fitWidthProperty().bind(photoFrame.widthProperty());
        image.setMouseTransparent(true);
        placeholder.setMouseTransparent(true);
        decision.setMouseTransparent(true);
        decision.getStyleClass().add("swipe-decision");
        StackPane.setAlignment(decision,Pos.TOP_CENTER);
        photoFrame.getChildren().add(decision);
        photoFrame.getStyleClass().add("swipe-photo");
        photoFrame.setMinHeight(320);
        photoFrame.setPrefHeight(320);
        photoFrame.setMaxHeight(320);
        previous.getStyleClass().add("secondary-button");
        next.getStyleClass().add("secondary-button");
        previous.setAccessibleText("Foto anterior");
        next.setAccessibleText("Próxima foto");
        previous.setOnAction(event -> showPhoto(photoIndex-1));
        next.setOnAction(event -> showPhoto(photoIndex+1));
        like.getStyleClass().add("profile-save");
        ignore.getStyleClass().add("secondary-button");
        like.setOnAction(event -> decide(true));
        ignore.setOnAction(event -> decide(false));
        photoFrame.setOnMousePressed(event -> {
            if (!busy && current!=null) dragStart=event.getSceneX();
        });
        photoFrame.setOnMouseDragged(event -> {
            if (busy || current==null) return;
            double distance=event.getSceneX()-dragStart;
            photoFrame.setTranslateX(Math.max(-120, Math.min(120,distance)));
            decision.setText(Math.abs(distance)<35 ? "" : distance>0 ? "LIKE" : "IGNORAR");
        });
        photoFrame.setOnMouseReleased(event -> {
            if (busy || current==null) return;
            double distance=event.getSceneX()-dragStart;
            decision.setText("");
            switch (SwipeDecision.from(distance)) {
                case LIKE -> decide(true);
                case IGNORE -> decide(false);
                case NONE -> resetPosition();
            }
        });
        load();
    }

    private void resetPosition() {
        var animation = new TranslateTransition(Duration.millis(140),photoFrame);
        animation.setToX(0);
        animation.play();
    }

    private void setBusy(boolean value) {
        busy=value;
        find.setDisable(value);
        reset.setDisable(value);
        search.setDisable(value);
        like.setDisable(value);
        ignore.setDisable(value);
        results.setDisable(value);
    }

    private void load() {
        if (busy) return;
        String query=search.getText().strip();
        if (query.codePointCount(0,query.length())>60) {
            status.error("Busque por um nome de até 60 caracteres.");
            return;
        }
        long attempt=++generation;
        current=null;
        results.getChildren().clear();
        setBusy(true);
        status.loading("Buscando perfis…");
        discovery.deck(query).whenComplete((people,error) -> Platform.runLater(() -> {
            if (attempt!=generation) return;
            setBusy(false);
            if (error!=null) { status.error(FriendCard.message(error)); return; }
            if (people.isEmpty()) {
                status.info("Nenhum perfil novo. Confira sua visibilidade em Perfil ou reveja os ignorados.");
                return;
            }
            status.clear();
            render(people.getFirst());
        }));
    }

    private void render(SupabaseFriends.Person person) {
        current=person;
        photoFrame.setTranslateX(0);
        decision.setText("");
        photos=List.of();
        photoIndex=0;
        image.setImage(null);
        placeholder.setText("Carregando fotos…");
        placeholder.setVisible(true);
        previous.setDisable(true);
        next.setDisable(true);
        progress.setText("—");
        var indicators = new HBox(12,previous,progress,next);
        indicators.setAlignment(Pos.CENTER);
        var actions = new HBox(12,ignore,like);
        actions.setAlignment(Pos.CENTER);
        var details=FriendCard.create(friends,person,this::load,false);
        var card=new VBox(12,photoFrame,indicators,details,actions);
        card.getStyleClass().add("discover-card");
        results.getChildren().setAll(card);
        long attempt=generation;
        discovery.photos(person.id()).whenComplete((found,error) -> Platform.runLater(() -> {
            if (attempt!=generation || current!=person) return;
            if (error!=null) { placeholder.setText("Fotos indisponíveis"); return; }
            photos=found;
            showPhoto(0);
        }));
    }

    private void showPhoto(int index) {
        image.setImage(null);
        placeholder.setVisible(true);
        if (photos.isEmpty()) {
            placeholder.setText("Sem foto compartilhada");
            progress.setText("0 / 0");
            previous.setDisable(true);
            next.setDisable(true);
            return;
        }
        photoIndex=Math.max(0,Math.min(index,photos.size()-1));
        progress.setText((photoIndex+1)+" / "+photos.size());
        previous.setDisable(photoIndex==0);
        next.setDisable(photoIndex==photos.size()-1);
        try {
            var photo=new Image(new ByteArrayInputStream(PhotoCodec.validated(photos.get(photoIndex).jpeg())),900,900,true,true);
            if (photo.isError()) throw new IllegalArgumentException();
            image.setImage(photo);
            placeholder.setVisible(false);
        } catch (Exception error) { placeholder.setText("Foto indisponível"); }
    }

    private void decide(boolean positive) {
        if (busy || current==null) return;
        var person=current;
        long attempt=generation;
        setBusy(true);
        resetPosition();
        status.loading(positive?"Enviando solicitação…":"Ignorando perfil…");
        var action=positive ? friends.act(person.id(),SupabaseFriends.Action.REQUEST) : discovery.skip(person.id());
        action.whenComplete((unused,error) -> Platform.runLater(() -> {
            if (attempt!=generation) return;
            setBusy(false);
            if (error==null) load(); else status.error(FriendCard.message(error));
        }));
    }
}
