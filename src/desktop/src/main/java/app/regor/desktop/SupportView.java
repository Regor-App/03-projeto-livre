package app.regor.desktop;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.net.URI;
import java.util.concurrent.CompletableFuture;

final class SupportView extends VBox {
    private static final String RELEASES = "https://github.com/Regor-App/03-projeto-livre/releases";
    private final ApiClient api;
    private final InlineStatus feedback = new InlineStatus();
    private final InlineStatus copyFeedback = new InlineStatus();
    private final TextArea report = new TextArea();
    private final Button check = button("Verificar conexão", true);
    private final Button copy = button("Copiar diagnóstico", false);

    SupportView(ApiClient api) {
        super(18);
        this.api = api;
        setMaxWidth(700);

        var title = label("Ajuda e diagnóstico", "page-title");
        var subtitle = label("Encontre informações da instalação e verifique a comunicação com o backend.", "page-lead");

        check.setOnAction(event -> checkConnection());
        var connection = card("Conexão com o backend",
            label("O teste consulta somente o endpoint de saúde da API. Ele não confirma o acesso ao banco de dados nem a sessão de login.", "page-lead"),
            check, feedback);
        feedback.info("Conexão ainda não verificada nesta tela.");

        report.setEditable(false);
        report.setWrapText(true);
        report.setPrefRowCount(7);
        report.setAccessibleText("Relatório técnico sem dados da conta");
        report.setText(ConnectionDiagnostic.report(ConnectionDiagnostic.Result.notChecked()));
        copy.setOnAction(event -> copyReport());
        var system = card("Informações da instalação",
            label("Revise o relatório antes de compartilhá-lo. Ele não inclui e-mail, senha, token, chave, URL da API ou caminhos de arquivos.", "page-lead"),
            report, copy, copyFeedback);

        var releases = button("Consultar releases", false);
        releases.setOnAction(event -> openReleases(releases));
        var updates = card("Atualizações e soluções",
            label("Use o Regor Launcher para instalar uma versão mais recente. Para atualizar o próprio launcher, baixe novamente o instalador na página de releases.", "page-lead"),
            releases, label("Se o backend não responder, feche o aplicativo e inicie novamente pelo launcher. Para erros de login, confira a internet e a confirmação do e-mail.", "page-lead"));
        getChildren().addAll(title, subtitle, connection, system, updates);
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

    private static VBox card(String title, javafx.scene.Node... children) {
        var box = new VBox(12, label(title, "section-title"));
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
