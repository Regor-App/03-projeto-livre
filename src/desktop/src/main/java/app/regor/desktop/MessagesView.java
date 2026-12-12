package app.regor.desktop;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

final class MessagesView extends VBox {
    private static final String CHAT_ICON = "M2 3 H18 V14 H9 L4 18 V14 H2 Z";
    private static final String SEND_ICON = "M3 10 L17 3 L12 17 L9.5 11.5 Z";

    private final SupabaseMessages api;
    private final SupabaseFriends friends;
    private final ListView<SupabaseMessages.Contact> contacts = new ListView<>();
    private final VBox thread = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(thread);
    private final Label conversation = new Label("Selecione um contato");
    private final StackPane conversationAvatar = new StackPane();
    private final InlineStatus status = new InlineStatus();
    private final TextArea draft = new TextArea();
    private final Label charCount = new Label("0 / 1000");
    private final Button send = new Button("Enviar"),
        read = new Button("Marcar lidas"),
        refresh = new Button("Atualizar"),
        block = new Button("Bloquear"),
        report = new Button("Denunciar");
    private List<SupabaseMessages.Message> messages = List.of();
    private UUID active;
    private UUID requestedContact;
    private long generation;
    private boolean busy, replacing;

    MessagesView(SupabaseMessages api, SupabaseFriends friends) {
        this(api, friends, null);
    }

    MessagesView(SupabaseMessages api, SupabaseFriends friends, UUID requestedContact) {
        super(14);
        this.requestedContact = requestedContact;
        this.api = api;
        this.friends = friends;
        setMaxWidth(1120);
        VBox.setVgrow(this, Priority.ALWAYS);

        var title = new Label("Mensagens");
        title.getStyleClass().add("page-title");
        var lead = new Label("Conversas de texto entre amigos adultos. Menores de 18 anos precisam de autorização. A descoberta de perfis não libera mensagens.");
        lead.setWrapText(true);
        lead.getStyleClass().add("page-lead");
        refresh.getStyleClass().add("secondary-button");
        refresh.setOnAction(e -> reload());
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var heading = new HBox(10, title, spacer, refresh);
        heading.setAlignment(Pos.CENTER_LEFT);

        contacts.getStyleClass().add("chat-contacts");
        VBox.setVgrow(contacts, Priority.ALWAYS);
        var emptyContacts = new Label("Nenhum contato disponível");
        emptyContacts.getStyleClass().add("page-lead");
        emptyContacts.setWrapText(true);
        emptyContacts.setStyle("-fx-text-alignment: center;");
        contacts.setPlaceholder(emptyContacts);
        contacts.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(SupabaseMessages.Contact item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                var nameLabel = new Label(item.name());
                nameLabel.getStyleClass().add("field-label");
                nameLabel.setWrapText(false);
                var grow = new Region();
                HBox.setHgrow(grow, Priority.ALWAYS);
                var row = new HBox(10, RegorUi.avatar(item.name(), 36), nameLabel, grow);
                row.setAlignment(Pos.CENTER_LEFT);
                row.prefWidthProperty().bind(contacts.widthProperty().subtract(28));
                row.maxWidthProperty().bind(contacts.widthProperty().subtract(28));
                if (item.unread() > 0) {
                    row.getChildren().add(RegorUi.badge(Long.toString(item.unread()), "pill-rose"));
                }
                setText(null);
                setGraphic(row);
            }
        });
        contacts.getSelectionModel().selectedItemProperty().addListener((obs, old, item) -> {
            if (!replacing) {
                this.requestedContact = null;
                active = item == null ? null : item.id();
                draft.clear();
                loadThread();
            }
        });

        var contactsHeader = new Label("CONTATOS");
        contactsHeader.getStyleClass().add("sidebar-section");
        var leftSidebar = new VBox(8, contactsHeader, contacts);
        leftSidebar.getStyleClass().add("chat-sidebar");
        leftSidebar.setPrefWidth(275);
        leftSidebar.setMinWidth(225);

        conversation.getStyleClass().add("section-title");
        conversation.setWrapText(true);
        for (var action : List.of(read, block, report)) {
            action.getStyleClass().addAll("secondary-button", "compact-action");
        }
        var controls = new FlowPane(6, 6, read, block, report);
        controls.setAlignment(Pos.CENTER_RIGHT);
        var headerGrow = new Region();
        HBox.setHgrow(headerGrow, Priority.ALWAYS);
        var chatHeader = new HBox(12, conversationAvatar, conversation, headerGrow, controls);
        chatHeader.setAlignment(Pos.CENTER_LEFT);
        chatHeader.getStyleClass().add("chat-header");

        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("dashboard-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        draft.setPromptText("Escreva uma mensagem (até 1.000 caracteres)…");
        draft.setWrapText(true);
        draft.setPrefRowCount(2);
        HBox.setHgrow(draft, Priority.ALWAYS);
        charCount.getStyleClass().add("profile-count");
        draft.textProperty().addListener((obs, old, value) -> {
            int len = value.strip().codePointCount(0, value.strip().length());
            charCount.setText(len + " / 1000");
            updateButtons();
        });

        send.getStyleClass().add("profile-save");
        send.setGraphic(RegorUi.icon(SEND_ICON));
        send.setContentDisplay(ContentDisplay.RIGHT);
        send.setMinWidth(Region.USE_PREF_SIZE);
        var sendCol = new VBox(6, send, charCount);
        sendCol.setMinWidth(Region.USE_PREF_SIZE);
        sendCol.setAlignment(Pos.BOTTOM_RIGHT);
        var composer = new HBox(12, draft, sendCol);
        composer.setAlignment(Pos.BOTTOM_LEFT);
        composer.getStyleClass().add("chat-composer");

        var right = new VBox(12, chatHeader, scroll, composer);
        right.getStyleClass().add("profile-form");
        right.setMinWidth(0);
        HBox.setHgrow(right, Priority.ALWAYS);

        var layout = new HBox(16, leftSidebar, right);
        VBox.setVgrow(layout, Priority.ALWAYS);

        send.setOnAction(e -> {
            if (active == null || busy) return;
            var body = draft.getText().strip();
            mutate(api.send(active, body), true);
        });
        read.setOnAction(e -> {
            if (active != null && !messages.isEmpty() && !busy) {
                mutate(api.read(active, messages.getFirst().id()), false);
            }
        });
        block.setOnAction(e -> {
            if (active == null || busy) return;
            var dialog = new Alert(Alert.AlertType.CONFIRMATION, "Bloquear este contato e encerrar a conversa?", ButtonType.CANCEL, ButtonType.OK);
            dialog.initOwner(getScene().getWindow());
            RegorDialogs.style(dialog, getScene().getWindow());
            if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) mutate(friends.block(active, true), true);
        });
        report.setOnAction(e -> {
            if (active == null || busy) return;
            var dialog = new ChoiceDialog<>(SupabaseFriends.Reason.HARASSMENT, SupabaseFriends.Reason.values());
            dialog.initOwner(getScene().getWindow());
            RegorDialogs.style(dialog, getScene().getWindow());
            dialog.setTitle("Denunciar");
            dialog.setHeaderText("Selecione o motivo da denúncia");
            dialog.showAndWait().ifPresent(reason -> mutate(friends.report(active, reason), false));
        });

        getChildren().addAll(new VBox(4, heading, lead), status, layout);
        reload();
    }

    private void updateButtons() {
        boolean unavailable = busy || active == null;
        contacts.setDisable(busy);
        refresh.setDisable(busy);
        draft.setDisable(unavailable);
        block.setDisable(unavailable);
        report.setDisable(unavailable);
        read.setDisable(unavailable || messages.stream().noneMatch(m -> !m.mine() && !m.read()));
        int length = draft.getText().strip().codePointCount(0, draft.getText().strip().length());
        send.setDisable(unavailable || length < 1 || length > 1000);
    }

    private void clearThread() {
        messages = List.of();
        thread.getChildren().clear();
        conversation.setText("Selecione um contato");
        conversationAvatar.getChildren().setAll(RegorUi.iconBox(CHAT_ICON, 38));
        thread.getChildren().add(RegorUi.emptyState(CHAT_ICON,
            "Nenhuma conversa selecionada",
            "Escolha um contato na coluna ao lado para visualizar o histórico e enviar mensagens."));
    }

    private void reload() {
        long request = ++generation;
        busy = true;
        clearThread();
        updateButtons();
        status.loading("Atualizando contatos…");
        api.contacts().whenComplete((items, error) -> Platform.runLater(() -> {
            if (request != generation) return;
            replacing = true;
            contacts.getItems().clear();
            if (error != null) {
                active = null;
                draft.clear();
                busy = false;
                replacing = false;
                updateButtons();
                status.error("Não foi possível atualizar os contatos.");
                return;
            }
            contacts.getItems().setAll(items);
            UUID target = requestedContact != null ? requestedContact : active;
            var selected = items.stream().filter(c -> c.id().equals(target)).findFirst();
            if (requestedContact != null) {
                if (selected.isEmpty()) {
                    active = null;
                    draft.clear();
                    contacts.getSelectionModel().clearSelection();
                    replacing = false;
                    busy = false;
                    updateButtons();
                    status.error("As mensagens com este amigo ainda não estão disponíveis.");
                    return;
                }
                active = requestedContact;
                requestedContact = null;
            }
            if (selected.isEmpty() && !items.isEmpty()) {
                selected = java.util.Optional.of(items.getFirst());
                draft.clear(); // Never transfer a draft to a different recipient.
                active = items.getFirst().id();
            }
            if (selected.isPresent()) contacts.getSelectionModel().select(selected.get());
            else { active = null; draft.clear(); }
            replacing = false;
            busy = false;
            status.clear();
            loadThread();
        }));
    }

    private void loadThread() {
        long request = ++generation;
        clearThread();
        if (active == null) { busy = false; updateButtons(); return; }
        busy = true;
        updateButtons();
        var item = contacts.getSelectionModel().getSelectedItem();
        if (item != null) {
            conversation.setText(item.name());
            conversationAvatar.getChildren().setAll(RegorUi.avatar(item.name(), 38));
        }
        thread.getChildren().clear();
        status.loading("Carregando conversa…");
        api.thread(active).whenComplete((items, error) -> Platform.runLater(() -> {
            if (request != generation) return;
            busy = false;
            if (error != null) {
                active = null;
                draft.clear();
                contacts.getSelectionModel().clearSelection();
                status.error("Não foi possível carregar a conversa.");
                updateButtons();
                return;
            }
            messages = items;
            if (items.isEmpty()) {
                thread.getChildren().add(RegorUi.emptyState(CHAT_ICON,
                    "Inicie a conversa",
                    "Ainda não há mensagens neste histórico. Escreva abaixo para enviar a primeira mensagem."));
            }
            for (var message : items.reversed()) {
                var text = new Label(message.body());
                text.setWrapText(true);
                text.setMaxWidth(440);
                var date = new Label(message.time().atZoneSameInstant(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))
                    + (message.mine() ? (message.read() ? " · Lida" : " · Enviada") : ""));
                date.getStyleClass().add("profile-count");
                var bubble = new VBox(5, text, date);
                bubble.getStyleClass().addAll("chat-bubble", message.mine() ? "chat-own" : "chat-other");
                var row = new HBox(bubble);
                row.setAlignment(message.mine() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
                thread.getChildren().add(row);
            }
            status.clear();
            updateButtons();
            Platform.runLater(() -> scroll.setVvalue(1));
        }));
    }

    private void mutate(CompletableFuture<Void> action, boolean clearDraft) {
        long request = ++generation;
        busy = true;
        updateButtons();
        status.loading("Processando…");
        action.whenComplete((unused, error) -> Platform.runLater(() -> {
            if (request != generation) return;
            busy = false;
            if (error != null) { status.error(FriendCard.message(error)); updateButtons(); return; }
            if (clearDraft) draft.clear();
            reload();
        }));
    }
}
