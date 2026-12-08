final class LauncherSmokeTest {
    public static void main(String[] args) {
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
