package app.regor.desktop;

import java.io.ByteArrayInputStream;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

final class PhotosView extends VBox {
    private static final String PHOTO_ICON = "M2 3 H18 V17 H2 Z M5 14 L9 9 L12 12 L14 10 L18 15 M7 7 H7.2";
    private final SupabaseDiscovery discovery;
    private final TilePane slots = new TilePane(16, 16);
    private final InlineStatus status = new InlineStatus();

    PhotosView(SupabaseDiscovery discovery) {
        super(18);
        this.discovery = discovery;
        slots.setPrefColumns(3);
        slots.setPrefTileWidth(268);
        slots.setTileAlignment(Pos.TOP_LEFT);
        setMaxWidth(960);

        var title = new Label("Minhas fotos");
        title.getStyleClass().add("page-title");
        var refresh = new Button("Atualizar");
        refresh.getStyleClass().add("secondary-button");
        refresh.setOnAction(event -> load());
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var heading = new HBox(10, title, spacer, refresh);
        heading.setAlignment(Pos.CENTER_LEFT);

        var lead = new Label("Adicione até cinco fotos. A primeira posição é o cartão principal exibido em Descobrir.");
        lead.setWrapText(true);
        lead.getStyleClass().add("page-lead");

        var privacyText = new Label("Compartilhe apenas imagens autorizadas, sem dados pessoais ou localização. Fotos publicadas aparecem em Descobrir somente enquanto a visibilidade do seu perfil estiver ativada.");
        privacyText.setWrapText(true);
        privacyText.getStyleClass().add("page-lead");
        HBox.setHgrow(privacyText, Priority.ALWAYS);
        var privacyCard = new HBox(14, RegorUi.iconBox(PHOTO_ICON, 42), privacyText);
        privacyCard.setAlignment(Pos.CENTER_LEFT);
        privacyCard.getStyleClass().add("profile-form");

        getChildren().addAll(new VBox(4, heading, lead), privacyCard, status, slots);
        load();
    }

    private void load() {
        slots.setDisable(true);
        status.loading("Carregando fotos…");
        discovery.ownPhotos().whenComplete((photos, error) -> Platform.runLater(() -> {
            slots.setDisable(false);
            if (error != null) { status.error(FriendCard.message(error)); return; }
            status.clear();
            slots.getChildren().clear();
            for (int i = 1; i <= 5; i++) {
                final int slot = i;
                var photo = photos.stream().filter(item -> item.slot() == slot).findFirst().orElse(null);
                slots.getChildren().add(row(slot, photo));
            }
        }));
    }

    private VBox row(int slot, SupabaseDiscovery.Photo photo) {
        var preview = new ImageView();
        preview.setFitWidth(238);
        preview.setFitHeight(164);
        preview.setPreserveRatio(true);
        if (photo != null) try {
            preview.setImage(new Image(new ByteArrayInputStream(PhotoCodec.validated(photo.jpeg())), 238, 164, true, true));
        } catch (Exception ignored) {}

        var title = new Label(slot == 1 ? "Foto 1" : "Foto " + slot);
        title.getStyleClass().add("discover-name");
        var headerRow = new FlowPane(8, 6, title);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        if (slot == 1) {
            headerRow.getChildren().add(RegorUi.badge("PRINCIPAL", "pill-rose"));
        }

        var change = new Button(photo == null ? "Adicionar" : "Substituir");
        change.getStyleClass().addAll(photo == null ? "profile-save" : "secondary-button", "compact-action");
        change.setOnAction(event -> choose(slot));
        var remove = new Button("Remover");
        remove.getStyleClass().addAll("secondary-button", "compact-action");
        remove.setDisable(photo == null);
        remove.setOnAction(event -> change(discovery.savePhoto(slot, null)));

        var actions = new HBox(8, change, remove);
        var details = new VBox(10, headerRow, actions);

        var frame = new StackPane(preview);
        frame.getStyleClass().add("gallery-frame");
        frame.setMinHeight(168);
        frame.setPrefHeight(168);
        if (photo == null) {
            var placeholder = new Label("Espaço livre");
            placeholder.getStyleClass().add("profile-count");
            var emptyBox = new VBox(6, RegorUi.icon(PHOTO_ICON), placeholder);
            emptyBox.setAlignment(Pos.CENTER);
            frame.getChildren().add(emptyBox);
        }

        var row = new VBox(12, frame, details);
        row.setPrefWidth(268);
        row.setAlignment(Pos.TOP_LEFT);
        row.getStyleClass().addAll("discover-card", "gallery-card");
        return row;
    }

    private void choose(int slot) {
        var chooser = new FileChooser();
        chooser.setTitle("Selecionar foto de perfil");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imagens JPEG e PNG", "*.jpg", "*.jpeg", "*.png", "*.JPG", "*.JPEG", "*.PNG"));
        var owner = getScene().getWindow();
        var file = chooser.showOpenDialog(owner);
        if (file == null) return;
        var dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(owner);
        RegorDialogs.style(dialog, owner);
        dialog.setTitle("Compartilhar foto");
        dialog.setHeaderText("Adicionar esta foto ao seu perfil?");
        dialog.setContentText("A foto será visível em Descobrir quando seu perfil estiver visível. Confirme apenas se tiver autorização para compartilhá-la.");
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        change(CompletableFuture.supplyAsync(() -> {
            try { return PhotoCodec.encode(file.toPath()); }
            catch (Exception error) { throw new IllegalStateException("Não foi possível preparar a imagem. Escolha um JPEG ou PNG válido.", error); }
        }).thenCompose(data -> discovery.savePhoto(slot, data)));
    }

    private void change(CompletableFuture<Void> action) {
        slots.setDisable(true);
        status.loading("Salvando foto…");
        action.whenComplete((unused, error) -> Platform.runLater(() -> {
            slots.setDisable(false);
            if (error == null) load(); else status.error(FriendCard.message(error));
        }));
    }
}
