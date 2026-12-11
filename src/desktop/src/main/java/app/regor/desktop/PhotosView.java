package app.regor.desktop;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

final class PhotosView extends VBox {
    private final SupabaseDiscovery discovery;
    private final javafx.scene.layout.TilePane slots=new javafx.scene.layout.TilePane(14,14);
    private final InlineStatus status=new InlineStatus();

    PhotosView(SupabaseDiscovery discovery) {
        super(16);
        this.discovery=discovery;
        slots.setPrefColumns(3);
        slots.setPrefTileWidth(230);
        slots.setTileAlignment(Pos.TOP_CENTER);
        setMaxWidth(940);
        var title=new Label("Minhas fotos");
        title.getStyleClass().add("page-title");
        var lead=new Label("Adicione até cinco fotos. A primeira posição é a principal. Só compartilhe imagens que você tem autorização para publicar, sem informações pessoais ou localização.");
        lead.setWrapText(true);
        lead.getStyleClass().add("page-lead");
        var privacy=new Label("Fotos adicionadas aparecem para outras contas com descoberta ativada quando seu perfil está visível. Remova uma foto ou desative sua visibilidade para ocultá-la.");
        privacy.setWrapText(true);
        privacy.getStyleClass().add("page-lead");
        var refresh=new Button("Atualizar");
        refresh.getStyleClass().add("secondary-button");
        refresh.setOnAction(event->load());
        getChildren().addAll(title,lead,privacy,refresh,status,slots);
        load();
    }

    private void load() {
        slots.setDisable(true);
        status.loading("Carregando fotos…");
        discovery.ownPhotos().whenComplete((photos,error)->Platform.runLater(()->{
            slots.setDisable(false);
            if(error!=null){status.error(FriendCard.message(error));return;}
            status.clear();
            slots.getChildren().clear();
            for(int i=1;i<=5;i++) {
                final int slot=i;
                var photo=photos.stream().filter(item->item.slot()==slot).findFirst().orElse(null);
                slots.getChildren().add(row(slot,photo));
            }
        }));
    }

    private VBox row(int slot,SupabaseDiscovery.Photo photo) {
        var preview=new ImageView();
        preview.setFitWidth(180);
        preview.setFitHeight(150);
        preview.setPreserveRatio(true);
        if(photo!=null) try {
            preview.setImage(new Image(new ByteArrayInputStream(PhotoCodec.validated(photo.jpeg())),180,150,true,true));
        } catch(Exception ignored) {}
        var title=new Label(slot==1?"Foto principal":"Foto "+slot);
        title.getStyleClass().add("discover-name");
        var change=new Button(photo==null?"Adicionar":"Substituir");
        change.getStyleClass().add("secondary-button");
        change.setOnAction(event->choose(slot));
        var remove=new Button("Remover");
        remove.getStyleClass().add("secondary-button");
        remove.setDisable(photo==null);
        remove.setOnAction(event->change(discovery.savePhoto(slot,null)));
        var actions=new HBox(8,change,remove);
        var details=new VBox(6,title,actions);
        HBox.setHgrow(details,Priority.ALWAYS);
        var frame=new javafx.scene.layout.StackPane(preview);
        frame.getStyleClass().add("gallery-frame");
        frame.setMinHeight(150);
        frame.setPrefHeight(150);
        if(photo==null){
            var placeholder=new Label("Sem foto");
            placeholder.getStyleClass().add("page-lead");
            frame.getChildren().add(placeholder);
        }
        var row=new VBox(12,frame,details);
        row.setPrefWidth(230);
        row.setAlignment(Pos.TOP_LEFT);
        row.getStyleClass().addAll("discover-card","gallery-card");
        return row;
    }

    private void choose(int slot) {
        var chooser=new FileChooser();
        chooser.setTitle("Selecionar foto de perfil");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imagens JPEG e PNG","*.jpg","*.jpeg","*.png","*.JPG","*.JPEG","*.PNG"));
        var owner=getScene().getWindow();
        var file=chooser.showOpenDialog(owner);
        if(file==null)return;
        var dialog=new Alert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(owner);
        RegorDialogs.style(dialog,owner);
        dialog.setTitle("Compartilhar foto");
        dialog.setHeaderText("Adicionar esta foto ao seu perfil?");
        dialog.setContentText("A foto será visível em Descobrir quando seu perfil estiver visível. Confirme apenas se tiver autorização para compartilhá-la.");
        if(dialog.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        change(CompletableFuture.supplyAsync(()->{
            try{return PhotoCodec.encode(file.toPath());}
            catch(Exception error){throw new IllegalStateException("Não foi possível preparar a imagem. Escolha um JPEG ou PNG válido.",error);}
        }).thenCompose(data->discovery.savePhoto(slot,data)));
    }

    private void change(CompletableFuture<Void> action) {
        slots.setDisable(true);
        status.loading("Salvando foto…");
        action.whenComplete((unused,error)->Platform.runLater(()->{
            slots.setDisable(false);
            if(error==null)load();else status.error(FriendCard.message(error));
        }));
    }
}
