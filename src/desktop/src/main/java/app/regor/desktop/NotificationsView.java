package app.regor.desktop;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

final class NotificationsView extends VBox {
    private static final String BELL_ICON = "M3 15 H17 L15 12 V7 A5 5 0 0 0 5 7 V12 Z M8 18 H12";
    private static final String REQUEST_ICON = "M8 9 A3 3 0 1 0 8 3 A3 3 0 1 0 8 9 M1 18 Q1 11 8 11 Q15 11 15 18 M17 8 V14 M14 11 H20";
    private static final String ACCEPTED_ICON = "M4 10 L8 14 L16 6";

    private final SupabaseNotifications notifications;
    private final Runnable updateCount, openFriends;
    private final InlineStatus status = new InlineStatus();
    private final VBox results = new VBox(12);
    private final Button refresh = new Button("Atualizar");
    private final Button markAll = new Button("Marcar todas como lidas");
    private boolean busy;

    NotificationsView(SupabaseNotifications notifications, Runnable updateCount, Runnable openFriends) {
        super(16);
        this.notifications = notifications;
        this.updateCount = updateCount;
        this.openFriends = openFriends;
        setMaxWidth(1040);
        VBox.setVgrow(this, Priority.ALWAYS);

        var title = new Label("Notificações");
        title.getStyleClass().add("page-title");
        var subtitle = new Label("Solicitações de amizade e confirmações recentes.");
        subtitle.getStyleClass().add("page-lead");
        subtitle.setWrapText(true);

        refresh.getStyleClass().add("secondary-button");
        markAll.getStyleClass().add("secondary-button");
        refresh.setOnAction(event -> load());
        markAll.setOnAction(event -> change(notifications.markRead(null)));
        markAll.setDisable(true);

        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var headerRow = new HBox(10, title, spacer, markAll, refresh);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        var scroll = new ScrollPane(results);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("dashboard-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        getChildren().addAll(new VBox(4, headerRow, subtitle), status, scroll);
        load();
    }

    private void setBusy(boolean value) {
        busy = value;
        refresh.setDisable(value);
        markAll.setDisable(value);
        results.setDisable(value);
    }

    private void load() {
        if (busy) return;
        setBusy(true);
        status.loading("Carregando notificações…");
        notifications.list().thenCombine(notifications.unread(), Snapshot::new)
            .whenComplete((snapshot, error) -> Platform.runLater(() -> {
                setBusy(false);
                if (error != null) {
                    status.error(FriendCard.message(error));
                    markAll.setDisable(true);
                    return;
                }
                results.getChildren().clear();
                if (snapshot.items().isEmpty()) {
                    status.clear();
                    results.getChildren().add(RegorUi.emptyState(BELL_ICON,
                        "Tudo em dia por aqui",
                        "Quando alguém enviar ou aceitar uma solicitação de amizade, o aviso aparecerá nesta tela."));
                } else {
                    for (var notice : snapshot.items()) results.getChildren().add(card(notice));
                    status.info(snapshot.unread() == 0
                        ? "Todas as notificações foram lidas."
                        : snapshot.unread() + " não lida(s) · histórico recente");
                }
                markAll.setDisable(snapshot.unread() == 0);
                updateCount.run();
            }));
    }

    private VBox card(SupabaseNotifications.Notice notice) {
        var iconBox = RegorUi.iconBox(notice.kind() == SupabaseNotifications.Kind.REQUEST ? REQUEST_ICON : ACCEPTED_ICON, 44);
        var title = new Label(notice.description());
        title.getStyleClass().add("discover-name");
        title.setWrapText(true);

        var meta = new FlowPane(8, 6);
        meta.setAlignment(Pos.CENTER_LEFT);
        var date = new Label(notice.createdAt().atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")));
        date.getStyleClass().add("profile-count");
        meta.getChildren().add(date);
        meta.getChildren().add(RegorUi.badge(notice.read() ? "Lida" : "Nova", notice.read() ? "pill-neutral" : "pill-rose"));

        var textCol = new VBox(4, title, meta);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        var open = new Button("Abrir Amigos");
        open.getStyleClass().addAll("secondary-button", "compact-action");
        open.setOnAction(event -> openFriends.run());
        var actions = new FlowPane(8, 8, open);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (!notice.read()) {
            var read = new Button("Marcar como lida");
            read.getStyleClass().addAll("secondary-button", "compact-action");
            read.setOnAction(event -> { if (!busy) change(notifications.markRead(notice.id())); });
            actions.getChildren().add(read);
        }

        var row = new HBox(14, iconBox, textCol, actions);
        row.setAlignment(Pos.CENTER_LEFT);

        var card = new VBox(row);
        card.getStyleClass().addAll("discover-card", "notice-card");
        if (!notice.read()) card.getStyleClass().add("notice-unread");
        return card;
    }

    private void change(CompletableFuture<Void> action) {
        if (busy) return;
        setBusy(true);
        status.loading("Atualizando…");
        action.whenComplete((unused, error) -> Platform.runLater(() -> {
            setBusy(false);
            if (error == null) load();
            else status.error(FriendCard.message(error));
        }));
    }

    private record Snapshot(List<SupabaseNotifications.Notice> items, long unread) {}
}
