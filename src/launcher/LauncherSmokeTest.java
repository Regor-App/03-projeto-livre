final class LauncherSmokeTest {
    public static void main(String[] args) throws Exception {
        catalog();
        platform("Windows 11", "amd64", "win");
        platform("Mac OS X", "x86_64", "mac");
        platform("Mac OS X", "aarch64", "mac-aarch64");
        platform("Mac OS X", "arm64", "mac-aarch64");
        platform("Linux", "amd64", "linux");
        unsupported("Linux", "aarch64");
        unsupported("Windows", "arm64");
        unsupported("FreeBSD", "amd64");
        for (String value : new String[]{"1", "8080", "65535"}) {
            if (!UniversalLauncher.validPort(value)) throw new AssertionError("Valid port: " + value);
        }
        for (String value : new String[]{"0", "65536", "-1", "+80", "", "abc", "999999999999999", null}) {
            if (UniversalLauncher.validPort(value)) throw new AssertionError("Invalid port accepted: " + value);
        }
        System.out.println("Launcher smoke tests passed.");
    }

    private static void catalog() throws Exception {
        String assets = "[{\"name\":\"release.properties\"},{\"name\":\"Regor-win.jar\"},{\"name\":\"Regor-mac.jar\"},{\"name\":\"Regor-mac-aarch64.jar\"},{\"name\":\"Regor-linux.jar\"}]";
        String valid = "{\"tag_name\":\"v1.2.0\",\"draft\":false,\"prerelease\":false,\"assets\":" + assets + "}";
        String draft = valid.replace("\"draft\":false", "\"draft\":true");
        String pre = valid.replace("\"prerelease\":false", "\"prerelease\":true");
        String missing = valid.replace("release.properties", "notes.txt");
        String legacy = valid.replace("Regor-mac.jar", "other.jar");
        String malformed = valid.replace("v1.2.0", "../bad");
        var page = ReleaseCatalog.parse("[" + valid + "," + draft + "," + pre + "," + missing + "," + legacy + "," + malformed + "]");
        if (page.count() != 6 || !page.tags().equals(java.util.List.of("v1.2.0"))) {
            throw new AssertionError("Unexpected release catalog: " + page);
        }
        var ordered = ReleaseCatalog.ordered("v2.0.0", java.util.List.of("v1.9.0", "v1.10.0", "v2.0.0", "v1.9.0"));
        if (!ordered.equals(java.util.List.of("v2.0.0", "v1.10.0", "v1.9.0"))) throw new AssertionError("Version order");
        var staleLatest = ReleaseCatalog.ordered("v1.4.1", java.util.List.of("v1.5.0", "v1.4.0", "v1.4.1"));
        if (!staleLatest.equals(java.util.List.of("v1.5.0", "v1.4.1", "v1.4.0")))
            throw new AssertionError("Stale latest redirect must not override newer version");
        if (!ReleaseCatalog.ordered(null, java.util.List.of("v1.5.0", "v1.4.1", "../bad"))
                .equals(java.util.List.of("v1.5.0", "v1.4.1")))
            throw new AssertionError("Catalog fallback");
        if (!ReleaseCatalog.ordered("v1.5.0", java.util.List.of()).equals(java.util.List.of("v1.5.0")))
            throw new AssertionError("Manifest fallback");
        if (!ReleaseCatalog.ordered(null, java.util.List.of()).isEmpty())
            throw new AssertionError("Empty catalog");
        var manifest = new java.util.Properties();
        manifest.setProperty("version", "v1.2.0");
        for (String platform : java.util.List.of("win", "mac", "mac-aarch64", "linux")) {
            manifest.setProperty("sha." + platform, "a".repeat(64));
        }
        ReleaseCatalog.validateManifest(manifest, "v1.2.0");
        try {
            ReleaseCatalog.validateManifest(manifest, "v1.1.0");
            throw new AssertionError("Mismatched manifest accepted");
        } catch (java.io.IOException expected) {}
        manifest.remove("sha.win");
        try {
            ReleaseCatalog.validateManifest(manifest, "v1.2.0");
            throw new AssertionError("Missing checksum accepted");
        } catch (java.io.IOException expected) {}
    }

    private static void platform(String os, String arch, String expected) {
        if (!expected.equals(DownloadLauncher.detectPlatform(os, arch))
                || !expected.equals(UniversalLauncher.detectPlatform(os, arch))) {
            throw new AssertionError("Platform mismatch: " + os + "/" + arch);
        }
    }

    private static void unsupported(String os, String arch) {
        if (!"unsupported".equals(DownloadLauncher.detectPlatform(os, arch))) {
            throw new AssertionError("Unexpected download target: " + os + "/" + arch);
        }
        try {
            UniversalLauncher.detectPlatform(os, arch);
            throw new AssertionError("Unsupported architecture accepted");
        } catch (IllegalStateException expected) {
            // Unsupported platforms must fail explicitly.
        }
    }
}
