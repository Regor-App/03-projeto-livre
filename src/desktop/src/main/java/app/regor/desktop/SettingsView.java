package app.regor.desktop;

import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

final class SettingsView extends VBox {
    SettingsView(String email, Preferences preferences, Consumer<Boolean> theme,
                 Consumer<Boolean> hideEmail, Runnable editProfile, Runnable changePassword, Runnable logout, Runnable help) {
        super(18);
        setMaxWidth(920);
        var appearance = new CheckBox("Tema escuro no painel");
        appearance.setSelected(preferences.getBoolean("dark-dashboard", true));
        appearance.selectedProperty().addListener((obs, old, value) -> {
            preferences.putBoolean("dark-dashboard", value);
            theme.accept(value);
        });
        var reduceMotion = new CheckBox("Pular animação de abertura");
        reduceMotion.setSelected(preferences.getBoolean("skip-opening-animation", false));
        reduceMotion.selectedProperty().addListener((obs, old, value) -> preferences.putBoolean("skip-opening-animation", value));
        var appearanceCard = card("Aparência", appearance,
            label("A preferência fica salva neste computador. A tela de login utiliza a identidade escura do Regor.", "page-lead"),
            reduceMotion, label("A alteração da animação vale na próxima abertura do aplicativo.", "page-lead"));

        var hide = new CheckBox("Ocultar meu e-mail no cabeçalho");
        hide.setSelected(preferences.getBoolean("hide-account-email", false));
        hide.selectedProperty().addListener((obs, old, value) -> {
            preferences.putBoolean("hide-account-email", value);
            hideEmail.accept(value);
        });
        var profile = button("Gerenciar visibilidade do perfil", editProfile);
        var privacy = card("Privacidade", hide,
            label("Esta opção apenas oculta o endereço no painel deste dispositivo. Para controlar a visibilidade do seu perfil, abra a edição de perfil.", "page-lead"),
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
        var account = card("Conta", label(email, "section-title"), remembered, forget,
            label("O aplicativo não salva sua senha nas preferências locais.", "page-lead"));
        var security = card("Segurança", label("Altere sua senha confirmando o acesso ao seu e-mail. Você precisará entrar novamente depois da alteração.", "page-lead"),
            button("Alterar senha por e-mail", changePassword), button("Sair da conta", logout));
        var shortcuts = card("Atalhos de teclado",
            label("Use Ctrl no Windows/Linux ou Command no macOS.", "page-lead"),
            label("Ctrl/Command + 1 — Início\nCtrl/Command + 2 — Perfil\nCtrl/Command + 3 — Configurações\nCtrl/Command + 4 — Ajuda e diagnóstico\nCtrl/Command + B — Recolher ou expandir menu lateral", "page-lead"),
            label("Tab e Shift + Tab percorrem os controles. Enter ou Espaço ativam os botões.", "page-lead"));
        var about = card("Sobre o Regor", label("Versão instalada: " + AppVersion.current(), "section-title"),
            label("Java " + Runtime.version().feature() + " · " + System.getProperty("os.name") + " · " + System.getProperty("os.arch"), "page-lead"),
            button("Abrir ajuda e diagnóstico", help));
        getChildren().addAll(label("Configurações", "page-title"),
            label("Gerencie a aparência e a privacidade do aplicativo.", "page-lead"), appearanceCard, privacy, account, security, shortcuts, about);
    }

    private static VBox card(String title, javafx.scene.Node... children) {
        var box = new VBox(12, label(title, "section-title"));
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
