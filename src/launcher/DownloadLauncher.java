import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

public class DownloadLauncher {
    private static final Color BG = new Color(248, 246, 244);
    private static final Color PANEL = Color.WHITE;
    private static final Color INK = new Color(48, 41, 43);
    private static final Color MUTED = new Color(105, 88, 94);
    private static final Color PRIMARY = new Color(167, 35, 53);
    private static final Color LINE = new Color(226, 218, 219);
    private static final String RELEASES = "https://github.com/Regor-App/03-projeto-livre/releases";
    private static final String API = "https://api.github.com/repos/Regor-App/03-projeto-livre/releases";
    private final HttpClient client = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(15)).build();
    private record Target(String name, String id) {
        @Override public String toString() { return name; }
    }
    private record Version(String tag, boolean latest) {
        @Override public String toString() { return tag + (latest ? "  —  Mais recente" : ""); }
    }
    private static final Target[] TARGETS = {
        new Target("Windows · x64", "win"),
        new Target("macOS · Apple Silicon", "mac-aarch64"),
        new Target("macOS · Intel", "mac"),
        new Target("Linux · x64", "linux")
    };
    private JFrame frame;
    private JComboBox<Target> selector;
    private JComboBox<Version> versions;
    private JButton install, downloadOnly, refresh;
    private JLabel status, details;
    private JProgressBar progress;
    private boolean checking, downloading;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
                UIManager.put("ComboBox.background", PANEL);
                UIManager.put("ComboBox.foreground", INK);
                UIManager.put("ComboBox.selectionBackground", new Color(247, 231, 235));
                UIManager.put("ComboBox.selectionForeground", INK);
                new DownloadLauncher().show();
            } catch (Exception error) {
                JOptionPane.showMessageDialog(null, error.getMessage(), "Regor — Erro", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void show() {
        frame = new JFrame("Regor — Instalador");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 20));
        root.setBackground(BG);
        root.setBorder(new EmptyBorder(24, 28, 22, 28));

        var header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        var mark = new JLabel("R", SwingConstants.CENTER);
        mark.setFont(new Font("Serif", Font.BOLD, 32));
        mark.setForeground(Color.WHITE);
        mark.setBackground(PRIMARY);
        mark.setOpaque(true);
        mark.setPreferredSize(new Dimension(56, 56));
        var brand = new JPanel(new GridLayout(2, 1, 0, 1));
        brand.setOpaque(false);
        brand.add(label("Regor", 27, INK, true));
        brand.add(label("Instalador e atualizador", 13, MUTED, false));
        header.add(mark, BorderLayout.WEST);
        header.add(brand, BorderLayout.CENTER);
        root.add(header, BorderLayout.NORTH);

        var form = new JPanel(new GridBagLayout());
        form.setBackground(PANEL);
        form.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
            new EmptyBorder(20, 20, 20, 20)));
        var c = new GridBagConstraints();
        c.gridx = 0; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        int row = 0;
        addRow(form, c, row++, label("Instale ou atualize o Regor", 19, INK, true), 10);
        addRow(form, c, row++, label("Sistema operacional", 13, MUTED, true), 5);
        selector = new JComboBox<>(TARGETS);
        configureCombo(selector, "Sistema operacional");
        selector.setSelectedIndex(-1);
        for (int i = 0; i < TARGETS.length; i++) {
            if (TARGETS[i].id().equals(detectPlatform())) selector.setSelectedIndex(i);
        }
        addRow(form, c, row++, selector, 14);
        addRow(form, c, row++, label("Versão do aplicativo", 13, MUTED, true), 5);
        versions = new JComboBox<>();
        configureCombo(versions, "Versão do aplicativo");
        addRow(form, c, row++, versions, 8);
        details = label("Consultando versões disponíveis…", 12, MUTED, false);
        addRow(form, c, row++, details, 16);

        install = button("Instalar e abrir", true);
        downloadOnly = button("Apenas baixar JAR", false);
        install.addActionListener(event -> download(true));
        downloadOnly.addActionListener(event -> download(false));
        var actions = new JPanel(new GridLayout(1, 2, 10, 0));
        actions.setOpaque(false);
        actions.add(install); actions.add(downloadOnly);
        addRow(form, c, row++, actions, 0);
        root.add(form, BorderLayout.CENTER);

        var footer = new JPanel(new GridBagLayout());
        footer.setOpaque(false);
        var f = new GridBagConstraints();
        f.gridx = 0; f.weightx = 1; f.fill = GridBagConstraints.HORIZONTAL;
        progress = new JProgressBar();
        progress.setForeground(PRIMARY);
        progress.setStringPainted(false);
        progress.setPreferredSize(new Dimension(100, 7));
        progress.setVisible(false);
        addRow(footer, f, 0, progress, 8);
        status = label("Verificando releases…", 12, MUTED, false);
        addRow(footer, f, 1, status, 10);
        refresh = button("Verificar atualizações", false);
        refresh.addActionListener(event -> checkRelease());
        var releases = button("Histórico no GitHub", false);
        releases.addActionListener(event -> openHistory());
        var links = new JPanel(new GridLayout(1, 2, 10, 0));
        links.setOpaque(false); links.add(refresh); links.add(releases);
        addRow(footer, f, 2, links, 0);
        root.add(footer, BorderLayout.SOUTH);
        selector.addActionListener(event -> updateControls());
        versions.addActionListener(event -> updateControls());
        frame.setContentPane(root);
        frame.pack();
        frame.setMinimumSize(new Dimension(570, 460));
        frame.setSize(620, 510);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        checkRelease();
    }

    private static void addRow(JPanel panel, GridBagConstraints c, int row, JComponent node, int bottom) {
        c.gridy = row;
        c.insets = new Insets(0, 0, bottom, 0);
        panel.add(node, c);
    }

    private static JLabel label(String text, int size, Color color, boolean bold) {
        var label = new JLabel(text);
        label.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
        label.setForeground(color);
        return label;
    }

    private static JButton button(String text, boolean primary) {
        var button = new JButton(text);
        button.setFont(new Font("SansSerif", Font.BOLD, 13));
        button.setForeground(primary ? Color.WHITE : INK);
        button.setBackground(primary ? PRIMARY : PANEL);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setFocusPainted(true);
        button.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(primary ? PRIMARY : LINE), new EmptyBorder(11, 10, 11, 10)));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private static void configureCombo(JComboBox<?> combo, String name) {
        combo.setFont(new Font("SansSerif", Font.PLAIN, 14));
        combo.setBackground(PANEL);
        combo.setForeground(INK);
        combo.setPreferredSize(new Dimension(300, 39));
        combo.getAccessibleContext().setAccessibleName(name);
    }

    private void openHistory() {
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))
                throw new IOException("Navegador indisponível");
            Desktop.getDesktop().browse(URI.create(RELEASES));
        } catch (Exception error) {
            JOptionPane.showMessageDialog(frame, RELEASES, "Histórico de releases", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void checkRelease() {
        if (checking || downloading) return;
        checking = true;
        updateControls();
        status.setText("Consultando releases do GitHub…");
        progress.setIndeterminate(true);
        progress.setVisible(true);
        new SwingWorker<List<Version>, Void>() {
            @Override protected List<Version> doInBackground() throws Exception {
                String current = null;
                try {
                    current = readManifest(RELEASES + "/latest/download/release.properties", null)
                        .getProperty("version");
                } catch (Exception ignored) {
                    // The catalog can still identify a complete stable release.
                }
                var history = new ArrayList<String>();
                try {
                    for (int page = 1; page <= 10; page++) {
                        String json = new String(readLimited(API + "?per_page=100&page=" + page, 4_000_000), java.nio.charset.StandardCharsets.UTF_8);
                        var result = ReleaseCatalog.parse(json);
                        history.addAll(result.tags());
                        if (result.count() < 100) break;
                    }
                } catch (Exception ignored) {
                    // The latest manifest remains usable even if the history API is unavailable.
                }
                var ordered = ReleaseCatalog.ordered(current, history);
                // GitHub's latest-download redirect may lag behind the releases API.
                // Verify the highest candidate against its own immutable tag URL.
                String newest = null;
                var unavailable = new ArrayList<String>();
                for (String tag : ordered) {
                    if (tag.equals(current)) {
                        newest = tag;
                        break;
                    }
                    try {
                        readManifest(RELEASES + "/download/" + tag + "/release.properties", tag);
                        newest = tag;
                        break;
                    } catch (Exception ignored) {
                        unavailable.add(tag);
                    }
                }
                if (newest == null) throw new IOException("Nenhuma versão estável com manifesto válido.");
                ordered.removeAll(unavailable);
                String selected = newest;
                return ordered.stream()
                    .map(tag -> new Version(tag, tag.equals(selected))).toList();
            }
            @Override protected void done() {
                try {
                    var available = get();
                    versions.removeAllItems();
                    for (var version : available) versions.addItem(version);
                    versions.setSelectedIndex(0);
                    status.setText(available.size() == 1
                        ? "Versão atual disponível. Histórico não listado."
                        : available.size() + " versões disponíveis com manifesto.");
                } catch (Exception error) {
                    status.setText("Não foi possível consultar as releases. Tente novamente.");
                } finally {
                    checking = false;
                    progress.setIndeterminate(false);
                    progress.setVisible(false);
                    updateControls();
                }
            }
        }.execute();
    }

    private byte[] readLimited(String url, int limit) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url))
            .header("Accept", "application/json, */*")
            .header("User-Agent", "Regor-Launcher")
            .header("Cache-Control", "no-cache")
            .timeout(Duration.ofSeconds(30)).GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (var body = response.body()) {
            if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
            byte[] data = body.readNBytes(limit + 1);
            if (data.length > limit) throw new IOException("Resposta acima do limite.");
            return data;
        }
    }

    private Properties readManifest(String url, String expectedVersion) throws Exception {
        var manifest = new Properties();
        manifest.load(new ByteArrayInputStream(readLimited(url, 16384)));
        ReleaseCatalog.validateManifest(manifest, expectedVersion);
        return manifest;
    }

    private Path packagePath(Version version, Target target) {
        return Path.of(System.getProperty("user.home"), ".regor", "downloads",
            version.tag(), "Regor-" + target.id() + ".jar");
    }

    private void updateControls() {
        var target = (Target) selector.getSelectedItem();
        var version = (Version) versions.getSelectedItem();
        boolean idle = !checking && !downloading;
        boolean available = idle && version != null && target != null;
        selector.setEnabled(idle);
        versions.setEnabled(idle && versions.getItemCount() > 0);
        refresh.setEnabled(idle);
        downloadOnly.setEnabled(available);
        boolean nativeTarget = target != null && target.id().equals(detectPlatform());
        install.setEnabled(available && nativeTarget);
        if (version != null && target != null) {
            boolean cached = Files.isRegularFile(packagePath(version, target));
            install.setText(cached ? "Verificar e abrir" : "Instalar e abrir");
            details.setText(!nativeTarget ? "Outro sistema: apenas download disponível."
                : !version.latest() ? "Versão anterior · pode não funcionar com o serviço atual."
                : cached ? "Arquivo local encontrado · será verificado antes de abrir."
                : "Versão recomendada · verificação SHA-256 incluída.");
        } else {
            details.setText("Selecione um sistema e uma versão.");
        }
    }

    private void download(boolean execute) {
        if (checking || downloading) return;
        var target = (Target) selector.getSelectedItem();
        var version = (Version) versions.getSelectedItem();
        if (target == null || version == null) return;
        if (execute && !target.id().equals(detectPlatform())) return;
        if (execute && !version.latest() && JOptionPane.showConfirmDialog(frame,
            "Versões antigas podem não funcionar com o serviço atual. Abrir " + version.tag() + "?",
            "Executar versão anterior", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        downloading = true;
        updateControls();
        progress.setVisible(true);
        progress.setIndeterminate(true);
        status.setText("Baixando e verificando " + version.tag() + "…");
        new SwingWorker<Path, Void>() {
            @Override protected Path doInBackground() throws Exception {
                return downloadPackage(version, target);
            }
            @Override protected void done() {
                try {
                    Path file = get();
                    status.setText("Arquivo verificado: " + version.tag());
                    if (execute) {
                        launch(file);
                        frame.dispose();
                    } else {
                        JOptionPane.showMessageDialog(frame, "Arquivo salvo em:\n" + file,
                            "Download concluído", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception error) {
                    status.setText("Falha no download ou na verificação.");
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    JOptionPane.showMessageDialog(frame, cause.getMessage(), "Regor — Erro", JOptionPane.ERROR_MESSAGE);
                } finally {
                    downloading = false;
                    progress.setIndeterminate(false);
                    progress.setVisible(false);
                    updateControls();
                }
            }
        }.execute();
    }

    private Path downloadPackage(Version version, Target target) throws Exception {
        String prefix = RELEASES + "/download/" + version.tag() + "/";
        var manifest = readManifest(prefix + "release.properties", version.tag());
        String expected = manifest.getProperty("sha." + target.id());
        Path destination = packagePath(version, target);
        Files.createDirectories(destination.getParent());
        if (Files.isRegularFile(destination) && sha256(destination).equalsIgnoreCase(expected)) return destination;
        Path temporary = Files.createTempFile(destination.getParent(), "download-", ".tmp");
        try {
            var request = HttpRequest.newBuilder(URI.create(prefix + destination.getFileName()))
                .timeout(Duration.ofMinutes(5)).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                if (response.statusCode() != 200) throw new IOException("Download indisponível. HTTP " + response.statusCode());
                Files.copy(body, temporary, StandardCopyOption.REPLACE_EXISTING);
            }
            if (!sha256(temporary).equalsIgnoreCase(expected)) throw new IOException("Arquivo corrompido ou checksum inválido.");
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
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

}
