import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.swing.JOptionPane;

public class UniversalLauncher {

    private static Process backend;
    private static Process desktop;

    public static void main(String[] args) {

        Runtime.getRuntime().addShutdownHook(
                new Thread(UniversalLauncher::shutdown)
        );

        try {
            String platform = detectPlatform();
            Path temp = Files.createTempDirectory("regor-");

            Path backendJar = extract(
                    "/payload/backend.jar", temp
            );

            Path desktopJar = extract(
                    "/payload/" + platform + ".jar", temp
            );

            Path ready = temp.resolve("ready.txt");

            Properties config = new Properties();

            try (var input = UniversalLauncher.class
                    .getResourceAsStream("/regor.properties")) {
                if (input == null) {
                    throw new IllegalStateException("Configuração do pacote ausente. Baixe o Regor novamente.");
                }
                config.load(input);
            }

            String java = Path.of(
                    System.getProperty("java.home"),
                    "bin",
                    platform.equals("win") ? "java.exe" : "java"
            ).toString();

            ProcessBuilder server = new ProcessBuilder(
                    java,
                    "-jar", backendJar.toString(),
                    "--spring.profiles.active=standalone",
                    "--server.address=127.0.0.1",
                    "--server.port=0"
            );

            configure(server, config);

            server.environment().put(
                    "REGOR_READY_FILE", ready.toString()
            );

            server.redirectErrorStream(true);
            server.redirectOutput(
                    temp.resolve("backend.log").toFile()
            );

            backend = server.start();

            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(60);

            String port = "";

            while (System.nanoTime() < deadline) {

                if (!backend.isAlive()) {
                    throw new IllegalStateException(
                            "Backend encerrado. Consulte " + temp
                    );
                }

                if (Files.exists(ready)) {
                    port = Files.readString(ready).trim();

                    if (validPort(port)) {
                        break;
                    }
                }

                Thread.sleep(200);
            }

            if (!validPort(port)) {
                throw new IllegalStateException(
                        "Backend indisponível. Consulte " + temp
                );
            }

            ProcessBuilder app = new ProcessBuilder(
                    java,
                    "-Dregor.api.url=http://127.0.0.1:" + port,
                    "-jar", desktopJar.toString()
            );

            configure(app, config);

            app.redirectErrorStream(true);
            app.redirectOutput(
                    temp.resolve("desktop.log").toFile()
            );

            desktop = app.start();

            if (desktop.waitFor() != 0) {
                throw new IllegalStateException(
                        "Erro na interface. Consulte " + temp
                );
            }

        } catch (Exception error) {

            JOptionPane.showMessageDialog(
                    null,
                    error.getMessage(),
                    "Regor - Erro",
                    JOptionPane.ERROR_MESSAGE
            );

        } finally {
            shutdown();
        }
    }

    private static void configure(
            ProcessBuilder process, Properties config) {

        for (String key : List.of(
                "SUPABASE_URL",
                "SUPABASE_PUBLISHABLE_KEY")) {

            String value = process.environment().get(key);
            if (value == null || value.isBlank()) {
                value = config.getProperty(key);
                if (value == null || value.isBlank()) {
                    throw new IllegalStateException("Configuração obrigatória ausente: " + key);
                }
                process.environment().put(key, value);
            }
        }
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

        if (os.contains("mac") && (arm || x64))
            return arm ? "mac-aarch64" : "mac";

        if (os.contains("win") && x64)
            return "win";

        if (os.contains("linux") && x64)
            return "linux";

        throw new IllegalStateException(
                "Sistema ou arquitetura não suportada. Use Windows x64, macOS Intel/Apple Silicon ou Linux x64."
        );
    }

    static boolean validPort(String value) {
        if (value == null || !value.matches("[0-9]{1,5}")) return false;
        try {
            int port = Integer.parseInt(value);
            return port >= 1 && port <= 65535;
        } catch (NumberFormatException error) {
            return false;
        }
    }

    private static Path extract(
            String resource, Path directory) throws Exception {

        Path target = directory.resolve(
                Path.of(resource).getFileName()
        );

        try (var input = UniversalLauncher.class
                .getResourceAsStream(resource)) {

            if (input == null)
                throw new IllegalStateException(
                        "Arquivo ausente: " + resource
                );

            Files.copy(input, target);
        }

        return target;
    }

    private static void shutdown() {
        if (desktop != null)
            desktop.destroy();

        if (backend != null)
            backend.destroy();
    }
}