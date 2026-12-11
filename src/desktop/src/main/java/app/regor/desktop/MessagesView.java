package app.regor.desktop;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

final class MessagesView extends VBox {
    private final SupabaseMessages api;
    private final SupabaseFriends friends;
    private final ListView<SupabaseMessages.Contact> contacts=new ListView<>();
    private final VBox thread=new VBox(10);
    private final ScrollPane scroll=new ScrollPane(thread);
    private final Label conversation=new Label("Selecione um contato");
    private final InlineStatus status=new InlineStatus();
    private final TextArea draft=new TextArea();
    private final Button send=new Button("Enviar"), read=new Button("Marcar como lidas"),
        refresh=new Button("Atualizar"), block=new Button("Bloquear"), report=new Button("Denunciar");
    private List<SupabaseMessages.Message> messages=List.of();
    private UUID active;
    private long generation;
    private boolean busy, replacing;

    MessagesView(SupabaseMessages api, SupabaseFriends friends) {
        super(14);
        this.api=api; this.friends=friends;
        var title=new Label("Mensagens"); title.getStyleClass().add("page-title");
        var lead=new Label("Conversas de texto com contatos conhecidos e autorizados. A descoberta de perfis não libera mensagens.");
        lead.setWrapText(true); lead.getStyleClass().add("page-lead");
        refresh.getStyleClass().add("secondary-button"); refresh.setOnAction(e->reload());
        var spacer=new Region(); HBox.setHgrow(spacer,Priority.ALWAYS);
        var heading=new HBox(10,title,spacer,refresh); heading.setAlignment(Pos.CENTER_LEFT);
        contacts.getStyleClass().add("chat-contacts");
        contacts.setPrefWidth(210); contacts.setMinWidth(155);
        contacts.setPlaceholder(new Label("Nenhum contato autorizado"));
        contacts.getSelectionModel().selectedItemProperty().addListener((obs,old,item)->{
            if(!replacing){ active=item==null?null:item.id(); draft.clear(); loadThread(); }
        });
        conversation.getStyleClass().add("section-title"); conversation.setWrapText(true);
        scroll.setFitToWidth(true); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("dashboard-scroll"); VBox.setVgrow(scroll,Priority.ALWAYS);
        draft.setPromptText("Escreva uma mensagem (até 1.000 caracteres)");
        draft.setWrapText(true); draft.setPrefRowCount(2);
        draft.textProperty().addListener((obs,old,value)->updateButtons());
        send.getStyleClass().add("profile-save");
        for(var action:List.of(read,block,report))action.getStyleClass().add("secondary-button");
        var controls=new FlowPane(8,8,read,block,report);
        var composer=new VBox(8,draft,send);
        composer.getStyleClass().add("chat-composer");
        var right=new VBox(12,conversation,controls,scroll,composer);
        right.getStyleClass().add("profile-form"); right.setMinWidth(0); HBox.setHgrow(right,Priority.ALWAYS);
        var layout=new HBox(14,contacts,right); VBox.setVgrow(layout,Priority.ALWAYS);
        send.setOnAction(e->{
            if(active==null || busy)return;
            var body=draft.getText().strip();
            mutate(api.send(active,body),true);
        });
        read.setOnAction(e->{ if(active!=null && !messages.isEmpty() && !busy)mutate(api.read(active,messages.getFirst().id()),false); });
        block.setOnAction(e->{
            if(active==null||busy)return;
            var dialog=new Alert(Alert.AlertType.CONFIRMATION,"Bloquear este contato e encerrar a conversa?",ButtonType.CANCEL,ButtonType.OK);
            dialog.initOwner(getScene().getWindow()); RegorDialogs.style(dialog,getScene().getWindow());
            if(dialog.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK)mutate(friends.block(active,true),true);
        });
        report.setOnAction(e->{
            if(active==null||busy)return;
            var dialog=new ChoiceDialog<>(SupabaseFriends.Reason.HARASSMENT,SupabaseFriends.Reason.values());
            dialog.initOwner(getScene().getWindow()); RegorDialogs.style(dialog,getScene().getWindow());
            dialog.setTitle("Denunciar"); dialog.setHeaderText("Selecione o motivo da denúncia");
            dialog.showAndWait().ifPresent(reason->mutate(friends.report(active,reason),false));
        });
        getChildren().addAll(heading,lead,status,layout);
        reload();
    }
    private void updateButtons(){
        boolean unavailable=busy||active==null;
        contacts.setDisable(busy); refresh.setDisable(busy);
        draft.setDisable(unavailable); block.setDisable(unavailable); report.setDisable(unavailable);
        read.setDisable(unavailable||messages.stream().noneMatch(m->!m.mine()&&!m.read()));
        int length=draft.getText().strip().codePointCount(0,draft.getText().strip().length());
        send.setDisable(unavailable||length<1||length>1000);
    }
    private void clearThread(){
        messages=List.of(); thread.getChildren().clear(); conversation.setText("Selecione um contato");
    }
    private void reload(){
        long request=++generation; busy=true; clearThread(); updateButtons();
        status.loading("Atualizando contatos…");
        api.contacts().whenComplete((items,error)->Platform.runLater(()->{
            if(request!=generation)return;
            replacing=true; contacts.getItems().clear();
            if(error!=null){ active=null; draft.clear(); busy=false; replacing=false; updateButtons(); status.error("Não foi possível atualizar os contatos."); return; }
            contacts.getItems().setAll(items);
            var selected=items.stream().filter(c->c.id().equals(active)).findFirst();
            if(selected.isPresent())contacts.getSelectionModel().select(selected.get());
            else{active=null;draft.clear();}
            replacing=false; busy=false;
            status.clear(); loadThread();
        }));
    }
    private void loadThread(){
        long request=++generation;
        clearThread();
        if(active==null){busy=false;updateButtons();return;}
        busy=true;updateButtons();
        var item=contacts.getSelectionModel().getSelectedItem();
        if(item!=null)conversation.setText(item.name());
        status.loading("Carregando conversa…");
        api.thread(active).whenComplete((items,error)->Platform.runLater(()->{
            if(request!=generation)return;
            busy=false;
            if(error!=null){ active=null;draft.clear();contacts.getSelectionModel().clearSelection();status.error("Não foi possível carregar a conversa.");updateButtons();return;}
            messages=items;
            if(items.isEmpty()){
                var empty=new Label("Nenhuma mensagem disponível.");empty.getStyleClass().add("page-lead");thread.getChildren().add(empty);
            }
            for(var message:items.reversed()){
                var text=new Label(message.body()); text.setWrapText(true); text.setMaxWidth(420);
                var date=new Label(message.time().atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))+
                    (message.mine()?(message.read()?" · Lida":" · Enviada"):""));
                date.getStyleClass().add("profile-count");
                var bubble=new VBox(5,text,date);bubble.getStyleClass().addAll("chat-bubble",message.mine()?"chat-own":"chat-other");
                var row=new HBox(bubble);row.setAlignment(message.mine()?Pos.CENTER_RIGHT:Pos.CENTER_LEFT);
                thread.getChildren().add(row);
            }
            status.clear();updateButtons();Platform.runLater(()->scroll.setVvalue(1));
        }));
    }
    private void mutate(CompletableFuture<Void> action,boolean clearDraft){
        long request=++generation; busy=true;updateButtons();status.loading("Processando…");
        action.whenComplete((unused,error)->Platform.runLater(()->{
            if(request!=generation)return;
            busy=false;
            if(error!=null){status.error(FriendCard.message(error));updateButtons();return;}
            if(clearDraft)draft.clear();
            reload();
        }));
    }
}
