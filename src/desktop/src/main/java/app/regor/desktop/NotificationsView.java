package app.regor.desktop;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

final class NotificationsView extends VBox {
    private final SupabaseNotifications notifications;
    private final Runnable updateCount, openFriends;
    private final InlineStatus status = new InlineStatus();
    private final VBox results = new VBox(10);
    private final Button refresh = new Button("Atualizar");
    private final Button markAll = new Button("Marcar todas como lidas");
    private boolean busy;

    NotificationsView(SupabaseNotifications notifications, Runnable updateCount, Runnable openFriends) {
        super(16);
        this.notifications = notifications;
        this.updateCount = updateCount;
        this.openFriends = openFriends;
        setMaxWidth(1000);
        VBox.setVgrow(this, Priority.ALWAYS);
        var title = new Label("Notificações");
        title.getStyleClass().add("page-title");
        var subtitle = new Label("Solicitações de amizade e confirmações recentes.");
        subtitle.getStyleClass().add("page-lead");
        refresh.getStyleClass().add("secondary-button");
        markAll.getStyleClass().add("secondary-button");
        refresh.setOnAction(event -> load());
        markAll.setOnAction(event -> change(notifications.markRead(null)));
        markAll.setDisable(true);
        var scroll = new ScrollPane(results);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("dashboard-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(title, subtitle, new FlowPane(8, 8, refresh, markAll), status, scroll);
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
        notifications.list().thenCombine(notifications.unread(), (items, count) -> new Snapshot(items, count))
            .whenComplete((snapshot, error) -> Platform.runLater(() -> {
                setBusy(false);
                if (error != null) {
                    status.error(FriendCard.message(error));
                    markAll.setDisable(true);
                    return;
                }
                results.getChildren().clear();
                for (var notice : snapshot.items()) results.getChildren().add(card(notice));
                markAll.setDisable(snapshot.unread() == 0);
                status.info(snapshot.items().isEmpty() ? "Nenhuma notificação no momento."
                    : snapshot.unread() + " não lidas · até 100 avisos recentes");
                updateCount.run();
            }));
    }

    private VBox card(SupabaseNotifications.Notice notice) {
        var title = new Label(notice.description());
        title.getStyleClass().add("discover-name");
        title.setWrapText(true);
        var date = new Label(notice.createdAt().atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + (notice.read() ? " · Lida" : " · Nova"));
        date.getStyleClass().add("discover-bio");
        var open = new Button("Abrir Amigos");
        open.getStyleClass().add("secondary-button");
        open.setOnAction(event -> openFriends.run());
        var actions = new FlowPane(8, 8, open);
        if (!notice.read()) {
            var read = new Button("Marcar como lida");
            read.getStyleClass().add("secondary-button");
            read.setOnAction(event -> { if (!busy) change(notifications.markRead(notice.id())); });
            actions.getChildren().add(read);
        }
        var card = new VBox(8, title, date, actions);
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

    private record Snapshot(java.util.List<SupabaseNotifications.Notice> items, long unread) {}
}
