import javax.swing.*;
import javax.swing.border.EmptyBorder;

import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Properties;

public class DownloadLauncher {

    private static final Color BG = new Color(32, 28, 30);
    private static final Color PANEL = new Color(53, 44, 48);
    private static final Color PRIMARY = new Color(167, 35, 53);
    private static final Color WHITE = new Color(245, 245, 250);
    private static final Color MUTED = new Color(207, 190, 196);

    private static final String RELEASES = "https://github.com/Regor-App/03-projeto-livre/releases";
    private Properties release;
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15)).build();

    private record Target(String name, String id) {}

    private static final Target[] TARGETS = {
            new Target("Windows - 64 bits", "win"),
            new Target("macOS - Apple Silicon", "mac-aarch64"),
            new Target("macOS - Intel", "mac"),
            new Target("Linux - 64 bits", "linux")
    };

    private JFrame frame;
    private JComboBox<Target> selector;
    private JButton install;
    private JLabel status;
    private JProgressBar progress;

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            try {
                new DownloadLauncher().show();

            } catch (Exception error) {

                JOptionPane.showMessageDialog(
                        null,
                        error.getMessage(),
                        "Regor - Erro",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }

    private void show() {

        frame = new JFrame("Regor Launcher");

        frame.setSize(520, 460);
        frame.setResizable(false);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel root = new JPanel();

        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(BG);
        root.setBorder(new EmptyBorder(28, 28, 28, 28));

        JLabel logo = label("Regor", 36, WHITE);
        JLabel subtitle = label("Instalador e atualizador", 15, MUTED);

        JLabel title = label("Instale o Regor", 24, WHITE);

        JLabel description = label(
                "Selecione seu sistema operacional.",
                14,
                MUTED
        );

        selector = new JComboBox<>(TARGETS);

        selector.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 48)
        );

        selector.setBackground(PANEL);
        selector.setForeground(WHITE);
        selector.setFont(new Font("SansSerif", Font.PLAIN, 15));
        selector.getAccessibleContext().setAccessibleName("Sistema operacional");

        selector.setRenderer(new DefaultListCellRenderer() {

            @Override
            public Component getListCellRendererComponent(
                    JList<?> list,
                    Object value,
                    int index,
                    boolean selected,
                    boolean focused
            ) {

                super.getListCellRendererComponent(
                        list, value, index, selected, focused
                );

                if (value instanceof Target target) {
                    setText(target.name());
                }

                setBackground(selected ? PRIMARY : PANEL);
                setForeground(WHITE);
                setBorder(new EmptyBorder(10, 10, 10, 10));

                return this;
            }
        });

        String detected = detectPlatform();

        selector.setSelectedIndex(-1);

        for (int i = 0; i < TARGETS.length; i++) {

            if (TARGETS[i].id().equals(detected)) {
                selector.setSelectedIndex(i);
                break;
            }
        }

        install = new JButton("Instalar Regor");

        install.setBackground(PRIMARY);
        install.setForeground(Color.WHITE);
        install.setFocusPainted(true);
        install.getAccessibleContext().setAccessibleDescription("Baixar, verificar e executar o pacote escolhido");
        install.setBorderPainted(false);

        install.setFont(
                new Font("SansSerif", Font.BOLD, 16)
        );

        install.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 48)
        );

        install.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        install.addActionListener(event -> download());
        selector.addActionListener(event -> { if (!downloading && !checking) updateButton(); });

        progress = new JProgressBar();
        progress.setIndeterminate(false);
        progress.setVisible(false);
        progress.setForeground(PRIMARY);

        status = label(
                detected.equals("unsupported")
                        ? "Sistema não suportado. Selecione um pacote para baixar."
                        : "Sistema operacional detectado.",
                13,
                MUTED
        );

        root.add(logo);
        root.add(subtitle);
        root.add(Box.createVerticalStrut(30));
        root.add(title);
        root.add(Box.createVerticalStrut(8));
        root.add(description);
        root.add(Box.createVerticalStrut(18));
        root.add(selector);
        root.add(Box.createVerticalStrut(18));
        root.add(install);
        root.add(Box.createVerticalStrut(16));
        root.add(progress);
        root.add(Box.createVerticalStrut(10));
        root.add(status);
        JButton refresh = new JButton("Verificar atualizações");
        refresh.setAlignmentX(Component.LEFT_ALIGNMENT);
        refresh.addActionListener(event -> checkRelease());
        root.add(Box.createVerticalStrut(8));
        root.add(refresh);

        frame.setContentPane(root);
        frame.setVisible(true);
        checkRelease();
    }

    private boolean checking;
    private boolean downloading;

    private void checkRelease() {
        if (checking || downloading) return;
        checking = true;
        install.setEnabled(false);
        selector.setEnabled(false);
        status.setText("Consultando versão estável...");
        new SwingWorker<Properties, Void>() {
            @Override protected Properties doInBackground() throws Exception {
                var request = HttpRequest.newBuilder(URI.create(RELEASES + "/latest/download/release.properties"))
                        .timeout(Duration.ofSeconds(30)).GET().build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200 || response.body().length > 16384)
                    throw new IOException("Manifesto indisponível (HTTP " + response.statusCode() + ").");
                var manifest = new Properties();
                manifest.load(new ByteArrayInputStream(response.body()));
                String version = manifest.getProperty("version", "");
                if (!version.matches("v[0-9]+\\.[0-9]+\\.[0-9]+"))
                    throw new IOException("Versão inválida.");
                for (Target target : TARGETS) {
                    if (!manifest.getProperty("sha." + target.id(), "").matches("[a-fA-F0-9]{64}"))
                        throw new IOException("Manifesto incompleto.");
                }
                return manifest;
            }
            @Override protected void done() {
                checking = false;
                selector.setEnabled(true);
                try {
                    release = get();
                    updateButton();
                    install.setEnabled(selector.getSelectedItem() != null);
                } catch (Exception error) {
                    release = null;
                    status.setText("Sem versão disponível. Tente verificar novamente.");
                }
            }
        }.execute();
    }

    private Path packagePath(Target target) {
        return Path.of(System.getProperty("user.home"), ".regor", "downloads",
                release.getProperty("version"), "Regor-" + target.id() + ".jar");
    }

    private void updateButton() {
        if (release == null) return;
        Target target = (Target) selector.getSelectedItem();
        String version = release.getProperty("version");
        install.setEnabled(target != null && !checking && !downloading);
        status.setText("Versão disponível: " + version);
        if (target == null) {
            install.setText("Selecione seu sistema");
        } else if (Files.isRegularFile(packagePath(target))) {
            install.setText("Executar / verificar Regor");
        } else {
            Path parent = packagePath(target).getParent().getParent();
            boolean previous = false;
            if (Files.isDirectory(parent)) {
                try (var entries = Files.list(parent)) {
                    previous = entries.anyMatch(p -> Files.isRegularFile(p.resolve("Regor-" + target.id() + ".jar")));
                } catch (IOException ignored) {}
            }
            install.setText(previous ? "Atualizar Regor" : "Instalar Regor");
        }
    }

    private void download() {
        if (release == null || checking || downloading) return;

        Target target = (Target) selector.getSelectedItem();

        if (target == null) {
            status.setText("Selecione um sistema operacional.");
            return;
        }

        downloading = true;
        install.setEnabled(false);
        selector.setEnabled(false);

        progress.setVisible(true);
        progress.setIndeterminate(true);

        status.setText("Baixando e verificando o Regor...");

        new SwingWorker<Path, Void>() {

            @Override
            protected Path doInBackground() throws Exception {
                return downloadPackage(target);
            }

            @Override
            protected void done() {

                downloading = false;
                progress.setIndeterminate(false);
                progress.setVisible(false);

                install.setEnabled(true);
                selector.setEnabled(true);

                try {

                    Path file = get();

                    if (!target.id().equals(detectPlatform())) {

                        status.setText("Download concluído.");

                        JOptionPane.showMessageDialog(
                                frame,
                                "Arquivo salvo em:\n" + file,
                                "Regor",
                                JOptionPane.INFORMATION_MESSAGE
                        );

                        return;
                    }

                    status.setText("Iniciando Regor...");

                    launch(file);

                    frame.dispose();

                } catch (Exception error) {

                    status.setText("Falha ao instalar o Regor.");

                    Throwable cause = error.getCause() == null
                            ? error : error.getCause();

                    JOptionPane.showMessageDialog(
                            frame,
                            cause.getMessage(),
                            "Erro na instalação",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }

        }.execute();
    }

    private Path downloadPackage(Target target) throws Exception {

        String version = release.getProperty("version");

        String fileName = "Regor-" + target.id() + ".jar";

        String expectedHash = release.getProperty(
                "sha." + target.id()
        );

        if (expectedHash == null
                || !expectedHash.matches("[a-fA-F0-9]{64}")) {

            throw new IOException(
                    "Checksum da versão indisponível."
            );
        }

        Path directory = Path.of(
                System.getProperty("user.home"),
                ".regor",
                "downloads",
                version
        );

        Files.createDirectories(directory);

        Path destination = directory.resolve(fileName);

        // Reutiliza o arquivo se ele ja estiver instalado.
        if (Files.exists(destination)
                && sha256(destination).equalsIgnoreCase(expectedHash)) {

            return destination;
        }

        String url = RELEASES + "/download/" + version + "/" + fileName;

        Path temporary = Files.createTempFile(
                directory,
                "download-",
                ".tmp"
        );

        try {

            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(20))
                    .build();

            HttpRequest request = HttpRequest.newBuilder(
                            URI.create(url)
                    )
                    .timeout(Duration.ofMinutes(5))
                    .GET()
                    .build();

            var response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofInputStream()
            );

            try (var body = response.body()) {

                if (response.statusCode() != 200) {

                    throw new IOException(
                            "Download indisponível. HTTP "
                                    + response.statusCode()
                    );
                }

                Files.copy(
                        body,
                        temporary,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            if (!sha256(temporary).equalsIgnoreCase(expectedHash)) {

                throw new IOException(
                        "Arquivo corrompido ou checksum inválido."
                );
            }

            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }

            return destination;

        } finally {

            Files.deleteIfExists(temporary);
        }
    }

    private static String sha256(Path file) throws Exception {

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        try (var input = Files.newInputStream(file)) {

            byte[] buffer = new byte[8192];

            int count;

            while ((count = input.read(buffer)) != -1) {

                digest.update(buffer, 0, count);
            }
        }

        return HexFormat.of().formatHex(digest.digest());
    }

    private void launch(Path jar) throws IOException {

        boolean windows = System.getProperty("os.name")
                .toLowerCase(Locale.ROOT)
                .contains("win");

        String java = Path.of(
                System.getProperty("java.home"),
                "bin",
                windows ? "java.exe" : "java"
        ).toString();

        new ProcessBuilder(
                java,
                "-jar",
                jar.toAbsolutePath().toString()
        )
                .redirectErrorStream(true)
                .redirectOutput(
                        ProcessBuilder.Redirect.appendTo(
                                jar.getParent()
                                        .resolve("launcher.log")
                                        .toFile()
                        )
                )
                .start();
    }

    private static String detectPlatform() {
        return detectPlatform(System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    static String detectPlatform(String osName, String architecture) {
        String os = osName.toLowerCase(Locale.ROOT);
        String arch = architecture.toLowerCase(Locale.ROOT);

        boolean arm = arch.equals("aarch64")
                || arch.equals("arm64");

        boolean x64 = arch.equals("amd64")
                || arch.equals("x86_64");

        if (os.contains("win") && x64) {
            return "win";
        }

        if (os.contains("mac") && (arm || x64)) {
            return arm ? "mac-aarch64" : "mac";
        }

        if (os.contains("linux") && x64) {
            return "linux";
        }

        return "unsupported";
    }

    private JLabel label(String text, int size, Color color) {

        JLabel label = new JLabel(text);

        label.setForeground(color);

        label.setFont(
                new Font("SansSerif", Font.PLAIN, size)
        );

        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        return label;
    }
}