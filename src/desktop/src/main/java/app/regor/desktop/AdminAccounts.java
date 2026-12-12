package app.regor.desktop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;

final class AdminAccounts extends VBox {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth.Session session;
    private final TextField search = new TextField();
    private final ComboBox<String> filter = new ComboBox<>();
    private final Button previous = button("Anterior");
    private final Button next = button("Próxima");
    private final Label status = label("");
    private final VBox results = new VBox(12);
    private final FlowPane controls = new FlowPane(8, 8);
    private int page;
    private int revision;

    static void attach(SettingsView settings, SupabaseAuth.Session session) {
        var panel = new AdminAccounts(session);
        panel.request(-1).thenAccept(permission -> {
            if (!permission.asBoolean(false)) return;
            Platform.runLater(() -> {
                var open = button("Administração");
                open.setOnAction(event -> {
                    if (settings.getChildren().contains(panel)) {
                        settings.getChildren().remove(panel);
                        panel.clear();
                    } else {
                        settings.getChildren().add(2, panel);
                        panel.load(0);
                    }
                });
                settings.getChildren().add(1, open);
            });
        });
    }

    private AdminAccounts(SupabaseAuth.Session session) {
        super(12);
        this.session = session;
        getStyleClass().add("profile-form");
        var title = label("Contas · Confirmação de e-mail");
        title.getStyleClass().setAll("section-title");
        search.setPromptText("Nome, usuário ou ID");
        search.setPrefColumnCount(22);
        filter.getItems().addAll("Todos", "Confirmados", "Pendentes");
        filter.getSelectionModel().selectFirst();
        var submit = button("Consultar");
        controls.getChildren().addAll(search, filter, submit);
        getChildren().addAll(title, controls, status, results, new HBox(8, previous, next));
        submit.setOnAction(e -> load(0));
        search.setOnAction(e -> load(0));
        search.textProperty().addListener((obs, old, value) -> clear());
        filter.setOnAction(e -> load(0));
        previous.setOnAction(e -> load(page - 1));
        next.setOnAction(e -> load(page + 1));
    }

    private CompletableFuture<JsonNode> request(int target) {
        var body = JSON.createObjectNode().put("term", search.getText().strip()).put("page_no", target);
        int choice = filter.getSelectionModel().getSelectedIndex();
        if (choice == 0) body.putNull("confirmed");
        else body.put("confirmed", choice == 1);
        var request = SupabaseAuth.fromSession(session).request("/rest/v1/rpc/regor_admin_accounts")
            .header("Authorization", "Bearer " + session.accessToken())
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return SupabaseAuth.sendAsync(request).thenApply(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException();
            try {
                return JSON.readTree(response.body());
            } catch (java.io.IOException error) {
                throw new IllegalStateException(error);
            }
        });
    }

    private void clear() {
        revision++;
        controls.setDisable(false);
        results.getChildren().clear();
        previous.setDisable(true);
        next.setDisable(true);
        status.setText("Pressione Enter para consultar.");
    }

    private void load(int target) {
        clear();
        int current = revision;
        if (search.getText().length() > 128) {
            status.setText("Use até 128 caracteres.");
            return;
        }
        controls.setDisable(true);
        status.setText("Consultando…");
        request(target).whenComplete((rows, error) -> Platform.runLater(() -> {
            if (current != revision) return;
            controls.setDisable(false);
            if (error != null || rows == null || !rows.isArray()) {
                status.setText("Consulta indisponível. Confira sua conexão e permissão de acesso.");
                return;
            }
            page = target;
            previous.setDisable(page == 0);
            next.setDisable(rows.size() <= 20);
            status.setText(rows.isEmpty() ? "Nenhuma conta encontrada." : "Página " + (page + 1));
            for (int i = 0; i < Math.min(20, rows.size()); i++) {
                var row = rows.get(i);
                String user = row.path("username").asText("");
                String name = row.path("display_name").asText("Sem perfil");
                var heading = label(name + (user.isEmpty() ? "" : "  @" + user));
                heading.getStyleClass().setAll("discover-name");
                String state = row.path("verified").asBoolean() ? "confirmado" : "pendente";
                results.getChildren().add(new VBox(4, heading,
                    label("E-mail " + state + " · Cadastro (UTC) " + row.path("registered").asText("—")),
                    label("ID " + row.path("id").asText()), new Separator()));
            }
        }));
    }

    private static Button button(String text) {
        var button = new Button(text);
        button.getStyleClass().add("secondary-button");
        return button;
    }

    private static Label label(String text) {
        var label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("page-lead");
        return label;
    }
}
