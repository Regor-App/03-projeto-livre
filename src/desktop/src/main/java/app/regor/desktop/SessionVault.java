package app.regor.desktop;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

/** Uses the OS credential protection, never Preferences or files in plaintext. */
final class SessionVault {
    private static final String SERVICE = "app.regor.session";
    private final Preferences prefs = Preferences.userNodeForPackage(SessionVault.class).node("sessions");
    private final String scope;
    private final String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

    SessionVault(URI project) {
        scope = scopeFor(project);
    }

    static String scopeFor(URI project) {
        try {
            var origin = project.getScheme().toLowerCase(Locale.ROOT) + "://"
                + project.getHost().toLowerCase(Locale.ROOT) + ":" + project.getPort();
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(origin.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("Armazenamento indisponível.");
        }
    }

    boolean hasSaved() { return prefs.getBoolean("s-" + scope, false); }

    Optional<String> load() throws Exception {
        if (!hasSaved()) return Optional.empty();
        String encoded;
        if (os.startsWith("windows")) {
            encoded = dpapi(prefs.get("c-" + scope, ""), false);
        } else if (os.contains("mac")) {
            encoded = command(List.of("/usr/bin/security", "find-generic-password", "-s", SERVICE, "-a", scope, "-w"), "");
        } else if (os.contains("linux")) {
            encoded = command(List.of("secret-tool", "lookup", "service", SERVICE, "account", scope), "");
        } else throw new IOException("Armazenamento protegido indisponível.");
        return Optional.of(decode(encoded.strip()));
    }

    boolean save(String token) {
        if (token == null || token.isBlank()) { clear(); return false; }
        try {
            String encoded = encode(token);
            if (os.startsWith("windows")) {
                prefs.put("c-" + scope, dpapi(encoded, true));
            } else if (os.contains("mac")) {
                // The secret is sent to the interactive command's stdin, not its process arguments.
                command(List.of("/usr/bin/security", "-i"),
                    "add-generic-password -U -s " + SERVICE + " -a " + scope + " -w " + encoded + "\n");
            } else if (os.contains("linux")) {
                command(List.of("secret-tool", "store", "--label=Regor", "service", SERVICE, "account", scope), encoded);
            } else throw new IOException("Armazenamento protegido indisponível.");
            prefs.putBoolean("s-" + scope, true);
            prefs.flush();
            if (!load().filter(token::equals).isPresent()) throw new IOException("Falha ao confirmar armazenamento.");
            return true;
        } catch (Exception error) {
            clear();
            return false;
        }
    }

    void clear() {
        // Invalidate the local marker even if the OS vault is unavailable.
        try {
            prefs.remove("s-" + scope);
            prefs.remove("c-" + scope);
            prefs.flush();
        } catch (Exception ignored) {}
        try {
            if (os.contains("mac"))
                command(List.of("/usr/bin/security", "delete-generic-password", "-s", SERVICE, "-a", scope), "");
            else if (os.contains("linux"))
                command(List.of("secret-tool", "clear", "service", SERVICE, "account", scope), "");
        } catch (Exception ignored) {}
    }

    private static String dpapi(String value, boolean protect) throws Exception {
        if (value.isBlank()) throw new IOException("Credencial indisponível.");
        String expression = protect
            ? "[Convert]::ToBase64String([Security.Cryptography.ProtectedData]::Protect([Text.Encoding]::UTF8.GetBytes($v),$null,[Security.Cryptography.DataProtectionScope]::CurrentUser))"
            : "[Text.Encoding]::UTF8.GetString([Security.Cryptography.ProtectedData]::Unprotect([Convert]::FromBase64String($v),$null,[Security.Cryptography.DataProtectionScope]::CurrentUser))";
        String script = "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; $v=[Console]::In.ReadToEnd(); [Console]::Write(" + expression + ")";
        var root = System.getenv("SystemRoot");
        String executable = root == null || root.isBlank() ? "powershell.exe"
            : java.nio.file.Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString();
        return command(List.of(executable, "-NoLogo", "-NoProfile", "-NonInteractive", "-Command", script), value).strip();
    }

    static String encode(String token) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token.getBytes(StandardCharsets.UTF_8));
    }

    static String decode(String value) throws IOException {
        if (value.isBlank() || value.length() > 4096 || !value.matches("[A-Za-z0-9_-]+"))
            throw new IOException("Credencial inválida.");
        try {
            String token = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
            if (token.isBlank()) throw new IOException("Credencial inválida.");
            return token;
        } catch (IllegalArgumentException error) { throw new IOException("Credencial inválida."); }
    }

    private static String command(List<String> arguments, String input) throws Exception {
        var process = new ProcessBuilder(arguments).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            try (var stream = process.getOutputStream()) {
                stream.write(input.getBytes(StandardCharsets.UTF_8));
            }
            if (!process.waitFor(10, TimeUnit.SECONDS) || process.exitValue() != 0)
                throw new IOException("Cofre do sistema indisponível.");
            try (var stream = process.getInputStream()) {
                return new String(stream.readNBytes(16384), StandardCharsets.UTF_8);
            }
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }
}
