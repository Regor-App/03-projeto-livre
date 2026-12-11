package app.regor.desktop;

import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class SettingsView extends VBox {
    SettingsView(String email, Preferences preferences, Consumer<Boolean> theme,
                 Consumer<Boolean> hideEmail, Runnable editProfile, Runnable changePassword, Runnable logout, Runnable help) {
        super(16);
        setMaxWidth(960);

        var appearance = new CheckBox("Tema escuro no painel");
        appearance.setSelected(preferences.getBoolean("dark-dashboard", true));
        appearance.selectedProperty().addListener((obs, old, value) -> {
            preferences.putBoolean("dark-dashboard", value);
            theme.accept(value);
        });
        var reduceMotion = new CheckBox("Pular animação de abertura");
        reduceMotion.setSelected(preferences.getBoolean("skip-opening-animation", false));
        reduceMotion.selectedProperty().addListener((obs, old, value) -> preferences.putBoolean("skip-opening-animation", value));
        var appearanceCard = card("Aparência",
            "M10 2 V4 M10 16 V18 M2 10 H4 M16 10 H18 M14 10 A4 4 0 1 0 6 10 A4 4 0 1 0 14 10",
            appearance,
            label("A preferência fica salva neste computador e também pode ser alternada pelo botão de tema no cabeçalho.", "page-lead"),
            reduceMotion,
            label("A opção da animação de abertura entra em vigor na próxima inicialização.", "profile-count"));

        var hide = new CheckBox("Ocultar meu e-mail no cabeçalho");
        hide.setSelected(preferences.getBoolean("hide-account-email", false));
        hide.selectedProperty().addListener((obs, old, value) -> {
            preferences.putBoolean("hide-account-email", value);
            hideEmail.accept(value);
        });
        var profile = button("Gerenciar visibilidade do perfil", editProfile);
        var privacy = card("Privacidade",
            "M10 2 L17 5 V10 C17 14.5 13.8 17.5 10 18.5 C6.2 17.5 3 14.5 3 10 V5 Z",
            hide,
            label("Esta opção oculta apenas o chip de endereço no cabeçalho deste dispositivo. Para controlar se sua conta aparece em Descobrir, edite seu perfil.", "page-lead"),
            profile);

        var remembered = new Label();
        remembered.getStyleClass().add("page-lead");
        remembered.setWrapText(true);
        var forget = button("Limpar e-mail lembrado", () -> {
            preferences.remove("remembered-email");
            remembered.setText("E-mail removido do preenchimento automático.");
        });
        remembered.setText(preferences.get("remembered-email", "").isEmpty()
            ? "Nenhum e-mail lembrado neste computador."
            : "Um e-mail está salvo para preenchimento automático no login.");
        var account = card("Conta e segurança",
            "M10 10 A4 4 0 1 0 10 2 A4 4 0 1 0 10 10 M2 18 Q2 12 10 12 Q18 12 18 18",
            label(email, "discover-name"),
            remembered,
            label("O aplicativo nunca armazena sua senha em texto nas preferências locais. Para redefinir a senha, confirme o código enviado ao seu e-mail.", "page-lead"),
            new FlowPane(10, 10, forget, button("Alterar senha por e-mail", changePassword), button("Sair da conta", logout)));

        var shortcuts = card("Atalhos de teclado",
            "M2 5 H18 V15 H2 Z M5 8 H7 M9 8 H11 M13 8 H15 M6 12 H14",
            label("Use Ctrl no Windows/Linux ou Command no macOS:", "page-lead"),
            label("Ctrl/Command + 1 — Início\nCtrl/Command + 2 — Meu perfil\nCtrl/Command + 3 — Configurações\nCtrl/Command + 4 — Ajuda e diagnóstico\nCtrl/Command + B — Recolher ou expandir menu lateral", "field-label"),
            label("Tab e Shift + Tab percorrem todos os controles com indicador de foco visível.", "profile-count"));

        var about = card("Sobre o Regor",
            "M18 10 A8 8 0 1 1 2 10 A8 8 0 1 1 18 10 M10 9 V14 M10 6 V6.5",
            label("Versão instalada: " + AppVersion.current(), "discover-name"),
            label("Java " + Runtime.version().feature() + " · " + System.getProperty("os.name") + " · " + System.getProperty("os.arch"), "page-lead"),
            button("Abrir ajuda e diagnóstico", help));

        getChildren().addAll(
            new VBox(4, label("Configurações", "page-title"),
                label("Gerencie aparência, privacidade, segurança e atalhos do aplicativo.", "page-lead")),
            appearanceCard, privacy, account, shortcuts, about);
    }

    private static VBox card(String title, String svgPath, Node... children) {
        var header = new HBox(12, RegorUi.iconBox(svgPath, 38), label(title, "section-title"));
        header.setAlignment(Pos.CENTER_LEFT);
        var box = new VBox(12, header);
        box.getChildren().addAll(children);
        box.getStyleClass().add("profile-form");
        return box;
    }

    private static Button button(String text, Runnable action) {
        var button = new Button(text);
        button.getStyleClass().add("secondary-button");
        button.setOnAction(event -> action.run());
        return button;
    }

    private static Label label(String text, String style) {
        var label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }
}
