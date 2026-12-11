package app.regor.desktop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Starts only the desktop, using the JavaFX modules matching the installed JDK. */
public final class DesktopBootstrap {
    private DesktopBootstrap() {}

    static String classifier(String osName, String architecture) {
        String os = osName.toLowerCase(Locale.ROOT);
        String arch = architecture.toLowerCase(Locale.ROOT);
        boolean x64 = arch.equals("amd64") || arch.equals("x86_64");
        boolean arm = arch.equals("aarch64") || arch.equals("arm64");
        if (os.startsWith("windows") && x64) return "win";
        if (os.contains("mac") && x64) return "mac";
        if (os.contains("mac") && arm) return "mac-aarch64";
        if (os.contains("linux") && x64) return "linux";
        throw new IllegalArgumentException("Regor requer Windows x64, macOS Intel/Apple Silicon ou Linux x64.");
    }

    public static void main(String[] args) throws Exception {
        String platform = classifier(System.getProperty("os.name"), System.getProperty("os.arch"));
        Path ownJar = Path.of(DesktopBootstrap.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path modules = Files.createTempDirectory("regor-javafx-");
        Process child = null;
        Thread shutdown = null;
        int status;
        try {
            for (String module : List.of("base", "graphics", "controls")) {
                String name = "javafx-" + module + ".jar";
                try (var input = DesktopBootstrap.class.getResourceAsStream("/META-INF/regor/javafx/" + platform + "/" + name)) {
                    if (input == null) throw new IOException("Módulo JavaFX ausente: " + name);
                    Files.copy(input, modules.resolve(name));
                }
            }
            String java = ProcessHandle.current().info().command().orElseGet(() -> {
                Path executable = Path.of(System.getProperty("java.home"), "bin", "java");
                return Files.exists(executable) ? executable.toString() : executable.resolveSibling("java.exe").toString();
            });
            var command = new ArrayList<>(List.of(java, "--module-path", modules.toString(),
                "--add-modules", "javafx.controls"));
            String api = System.getProperty("regor.api.url");
            if (api != null) command.add("-Dregor.api.url=" + api);
            command.addAll(List.of("-cp", ownJar.toString(), "app.regor.desktop.Launcher"));
            command.addAll(Arrays.asList(args));
            child = new ProcessBuilder(command).inheritIO().start();
            Process running = child;
            shutdown = new Thread(running::destroy);
            Runtime.getRuntime().addShutdownHook(shutdown);
            status = child.waitFor();
        } finally {
            if (child != null && child.isAlive()) child.destroyForcibly();
            if (shutdown != null) Runtime.getRuntime().removeShutdownHook(shutdown);
            try (var files = Files.walk(modules)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
        }
        if (status != 0) System.exit(status);
    }
}
