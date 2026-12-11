package app.regor.desktop;

import java.awt.Desktop;
import java.net.URI;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class SupportView extends VBox {
    private static final String RELEASES = "https://github.com/Regor-App/03-projeto-livre/releases";
    private final ApiClient api;
    private final InlineStatus feedback = new InlineStatus();
    private final InlineStatus copyFeedback = new InlineStatus();
    private final TextArea report = new TextArea();
    private final Button check = button("Verificar conexão", true);
    private final Button copy = button("Copiar diagnóstico", false);

    SupportView(ApiClient api) {
        super(16);
        this.api = api;
        setMaxWidth(960);

        var title = label("Ajuda e diagnóstico", "page-title");
        var subtitle = label("Consulte detalhes técnicos da instalação e valide a comunicação com o backend.", "page-lead");

        check.setOnAction(event -> checkConnection());
        var connection = card("Conexão com o backend",
            "M3 10 H7 L9.5 4 L12.5 16 L15 10 H18",
            label("O teste consulta somente o endpoint público de saúde da API. Ele não verifica o banco de dados nem expõe credenciais da conta.", "page-lead"),
            check, feedback);
        feedback.info("Conexão ainda não verificada nesta tela.");

        report.setEditable(false);
        report.setWrapText(true);
        report.setPrefRowCount(7);
        report.getStyleClass().add("code-area");
        report.setAccessibleText("Relatório técnico sem dados da conta");
        report.setText(ConnectionDiagnostic.report(ConnectionDiagnostic.Result.notChecked()));
        copy.setOnAction(event -> copyReport());
        var system = card("Informações da instalação",
            "M4 3 H16 V17 H4 Z M7 7 H13 M7 10 H13 M7 13 H11",
            label("Revise o relatório antes de compartilhá-lo. Ele omite e-mail, senha, tokens, chaves, URL da API e caminhos locais.", "page-lead"),
            report, copy, copyFeedback);

        var releases = button("Consultar releases no GitHub", false);
        releases.setOnAction(event -> openReleases(releases));
        var updates = card("Atualizações e soluções",
            "M10 3 V13 M6 9 L10 13 L14 9 M4 17 H16",
            label("Use o Regor Launcher para instalar uma versão mais recente. Para atualizar o próprio launcher, baixe o instalador atualizado na página oficial de releases.", "page-lead"),
            releases,
            label("Se o backend não responder, feche o aplicativo e inicie novamente pelo launcher. Para erros de login, confira sua conexão e a confirmação do e-mail.", "profile-count"));

        getChildren().addAll(new VBox(4, title, subtitle), connection, system, updates);
    }

    private void checkConnection() {
        check.setDisable(true);
        copy.setDisable(true);
        feedback.loading("Verificando a API…");
        copyFeedback.clear();
        ConnectionDiagnostic.check(api).thenAccept(result -> Platform.runLater(() -> {
            report.setText(ConnectionDiagnostic.report(result));
            if (result.state() == ConnectionDiagnostic.State.AVAILABLE) {
                feedback.success("Backend acessível · " + result.elapsedMs() + " ms.");
            } else {
                feedback.error(result.description() + ". Verifique a conexão ou reinicie o aplicativo.");
            }
            check.setDisable(false);
            copy.setDisable(false);
        }));
    }

    private void copyReport() {
        try {
            var content = new ClipboardContent();
            content.putString(report.getText());
            if (Clipboard.getSystemClipboard().setContent(content)) {
                copyFeedback.success("Diagnóstico copiado.");
            } else {
                copyFeedback.error("Não foi possível copiar. Selecione o texto do relatório.");
            }
        } catch (RuntimeException error) {
            copyFeedback.error("Área de transferência indisponível. Copie o texto manualmente.");
        }
    }

    private void openReleases(Button button) {
        button.setDisable(true);
        CompletableFuture.supplyAsync(() -> {
            try {
                if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) return false;
                Desktop.getDesktop().browse(URI.create(RELEASES));
                return true;
            } catch (Exception error) {
                return false;
            }
        }).thenAccept(opened -> Platform.runLater(() -> {
            button.setDisable(false);
            if (!opened) {
                var alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                if (getScene() == null) return;
                alert.initOwner(getScene().getWindow());
                RegorDialogs.style(alert, getScene().getWindow());
                alert.setTitle("Página de releases");
                alert.setHeaderText("Não foi possível abrir o navegador.");
                var link = new javafx.scene.control.TextField(RELEASES);
                link.setEditable(false);
                alert.getDialogPane().setContent(link);
                alert.showAndWait();
            }
        }));
    }

    private static Button button(String text, boolean primary) {
        var button = new Button(text);
        button.getStyleClass().add(primary ? "profile-save" : "secondary-button");
        return button;
    }

    private static VBox card(String title, String svgPath, Node... children) {
        var header = new HBox(12, RegorUi.iconBox(svgPath, 38), label(title, "section-title"));
        header.setAlignment(Pos.CENTER_LEFT);
        var box = new VBox(12, header);
        box.getChildren().addAll(children);
        box.getStyleClass().add("profile-form");
        return box;
    }

    private static Label label(String text, String style) {
        var label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }
}
