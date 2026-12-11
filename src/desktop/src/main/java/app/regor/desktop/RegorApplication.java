package app.regor.desktop;

import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

public final class RegorApplication extends Application {
    private AuthView auth;
    private OpeningAnimation opening;
    private final ExecutorService sessionTasks = Executors.newSingleThreadExecutor();
    private SupabaseAuth.Session activeSession;
    private Timeline renewal;
    private boolean refreshing;
    private boolean persist;
    private boolean stopped;
    private long generation;

    @Override public void start(Stage stage) {
        stage.setTitle("Regor");
        stage.getIcons().add(RegorLogo.ORIGINAL);
        if (java.util.prefs.Preferences.userNodeForPackage(RegorApplication.class)
                .getBoolean("skip-opening-animation", false)) {
            restore(stage);
            return;
        }
        opening = new OpeningAnimation(() -> {
            opening = null;
            restore(stage);
        });
        opening.show();
    }

    private void restore(Stage stage) {
        showLoading(stage, "Verificando sua sessão…");
        long attempt = ++generation;
        sessionTasks.execute(() -> {
            SupabaseAuth.Session restored = null;
            boolean saved = false;
            String message = "";
            try {
                var client = SupabaseAuth.fromEnvironment();
                var vault = new SessionVault(client.project());
                if (vault.hasSaved()) {
                    var token = vault.load();
                    if (token.isPresent()) {
                        try {
                            restored = client.refresh(token.get());
                            saved = vault.save(restored.refreshToken());
                            if (!saved) message = "Sessão iniciada, mas o armazenamento seguro não pôde ser atualizado.";
                        } catch (SupabaseAuth.SessionExpiredException expired) {
                            vault.clear();
                            message = expired.getMessage();
                        }
                    }
                }
            } catch (Exception error) {
                message = "Não foi possível restaurar a sessão. Entre novamente ou reabra o Regor.";
            }
            var session = restored;
            var keep = saved;
            var notice = message;
            Platform.runLater(() -> {
                if (stopped || attempt != generation) return;
                if (session == null) showAuth(stage, notice);
                else showDashboard(stage, session, keep, notice);
            });
        });
    }

    private void showLoading(Stage stage, String message) {
        closeAuth();
        var progress = new ProgressIndicator();
        progress.setMaxSize(42, 42);
        var label = new Label(message);
        label.getStyleClass().add("auth-hint");
        var box = new VBox(18, RegorLogo.dark(76), progress, label);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("auth-root");
        stage.setTitle("Regor " + AppVersion.current());
        stage.setOnCloseRequest(null);
        stage.setMinWidth(420);
        stage.setMinHeight(480);
        stage.setScene(authScene(box));
        stage.show();
        OpeningAnimation.center(stage);
    }

    private void showAuth(Stage stage, String notice) {
        stage.setTitle("Regor " + AppVersion.current());
        stage.setOnCloseRequest(null);
        stage.setMinWidth(420);
        stage.setMinHeight(480);
        auth = new AuthView(ApiClient.fromEnvironment(), (session, keep) -> authenticated(stage, session, keep));
        if (!notice.isBlank()) auth.notice(notice);
        stage.setScene(authScene(auth));
        stage.show();
        OpeningAnimation.center(stage);
    }

    private void authenticated(Stage stage, SupabaseAuth.Session session, boolean keep) {
        showLoading(stage, "Preparando sua sessão…");
        long attempt = ++generation;
        sessionTasks.execute(() -> {
            boolean saved = false;
            try {
                var vault = new SessionVault(SupabaseAuth.fromEnvironment().project());
                if (keep) saved = vault.save(session.refreshToken());
                else vault.clear();
            } catch (Exception ignored) {}
            var retained = saved;
            Platform.runLater(() -> {
                if (stopped || attempt != generation) return;
                showDashboard(stage, session, retained, keep && !retained
                    ? "Não foi possível usar o cofre do sistema. Você precisará entrar novamente ao reabrir o Regor." : "");
            });
        });
    }

    private void showDashboard(Stage stage, SupabaseAuth.Session session, boolean keep, String notice) {
        activeSession = session;
        persist = keep;
        if (renewal != null) renewal.stop();
        renewal = new Timeline(new KeyFrame(Duration.seconds(30), event -> renew(stage)));
        renewal.setCycleCount(Animation.INDEFINITE);
        renewal.play();
        checkProfile(stage,session,notice);
    }

    private void checkProfile(Stage stage, SupabaseAuth.Session session, String notice) {
        showLoading(stage,"Carregando seu perfil…");
        long attempt=generation;
        try {
            var client=SupabaseAuth.fromEnvironment();
            new SupabaseProfiles(client,session).load().whenComplete((profile,error)->Platform.runLater(()->{
                if(stopped||attempt!=generation||activeSession!=session)return;
                if(error!=null){showProfileRetry(stage,session,notice);return;}
                if(profile.isPresent()){openDashboard(stage,session,notice);return;}
                var wizard=new OnboardingView(new SupabaseOnboarding(client,session),
                    ()->openDashboard(stage,session,notice),()->logout(stage));
                var wrapper=new javafx.scene.layout.StackPane(wizard);
                wrapper.setPadding(new javafx.geometry.Insets(24));
                wrapper.getStyleClass().add("dashboard");
                var scroll=new javafx.scene.control.ScrollPane(wrapper);
                scroll.setFitToWidth(true);
                scroll.setFitToHeight(true);
                scroll.getStyleClass().add("dashboard-scroll");
                var scene=new Scene(scroll,850,720);
                scene.getStylesheets().add(getClass().getResource("dashboard.css").toExternalForm());
                stage.setScene(scene);
                stage.setMinWidth(420);
                stage.setMinHeight(480);
                stage.show();
                OpeningAnimation.center(stage);
            }));
        } catch(RuntimeException error){showProfileRetry(stage,session,notice);}
    }

    private void showProfileRetry(Stage stage, SupabaseAuth.Session session, String notice) {
        var retry=new javafx.scene.control.Button("Tentar novamente");
        var exit=new javafx.scene.control.Button("Sair da conta");
        var message=new Label("Não foi possível verificar seu perfil. Confira a conexão.");
        message.setWrapText(true);
        retry.setOnAction(event->checkProfile(stage,session,notice));
        exit.setOnAction(event->logout(stage));
        var box=new VBox(16,message,retry,exit);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("auth-root");
        stage.setScene(authScene(box));
    }

    private void openDashboard(Stage stage,SupabaseAuth.Session session,String notice) {
        if(stopped||activeSession!=session)return;
        new DashboardView().show(stage,session,()->logout(stage));
        if (!notice.isBlank()) {
            var dialog = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
            dialog.initOwner(stage);
            RegorDialogs.style(dialog, stage);
            dialog.setTitle("Manter conectado");
            dialog.setHeaderText(null);
            dialog.setContentText(notice);
            dialog.show();
        }
    }

    private void renew(Stage stage) {
        var session = activeSession;
        if (session == null || refreshing || !session.needsRefresh(Instant.now())) return;
        refreshing = true;
        long attempt = generation;
        boolean keep = persist;
        sessionTasks.execute(() -> {
            boolean expired = false;
            boolean saved = keep;
            try {
                var client = SupabaseAuth.fromEnvironment();
                try {
                    var renewed = client.refresh(session.refreshToken());
                    session.replaceWith(renewed);
                    if (keep) saved = new SessionVault(client.project()).save(session.refreshToken());
                } catch (SupabaseAuth.SessionExpiredException error) {
                    new SessionVault(client.project()).clear();
                    expired = true;
                }
            } catch (Exception ignored) {
                // Temporary connection failures are retried on the next interval.
            }
            boolean invalid = expired;
            boolean retained = saved;
            Platform.runLater(() -> {
                if (stopped || attempt != generation || activeSession != session) return;
                refreshing = false;
                persist = retained;
                if (invalid) {
                    renewal.stop();
                    activeSession = null;
                    generation++;
                    showAuth(stage, "Sua sessão expirou. Entre novamente.");
                }
            });
        });
    }

    private void logout(Stage stage) {
        var session = activeSession;
        activeSession = null;
        persist = false;
        refreshing = false;
        if (renewal != null) renewal.stop();
        showLoading(stage, "Encerrando sua sessão…");
        long attempt = ++generation;
        sessionTasks.execute(() -> {
            try {
                var client = SupabaseAuth.fromEnvironment();
                new SessionVault(client.project()).clear();
                if (session != null) client.revoke(session);
            } catch (Exception ignored) {}
            Platform.runLater(() -> {
                if (!stopped && attempt == generation) showAuth(stage, "");
            });
        });
    }

    private Scene authScene(Parent root) {
        var scene = new Scene(root, 1050, 690);
        scene.getStylesheets().add(getClass().getResource("style.css").toExternalForm());
        return scene;
    }

    private void closeAuth() {
        if (auth != null) { auth.dispose(); auth = null; }
    }

    @Override public void stop() {
        stopped = true;
        generation++;
        if (renewal != null) renewal.stop();
        if (opening != null) { opening.stop(); opening = null; }
        closeAuth();
        sessionTasks.shutdown();
    }
}
