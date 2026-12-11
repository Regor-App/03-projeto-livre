package app.regor.backend;

/** Compatibility entry point. The application has one Spring Boot configuration. */
public final class BackendApplication {
    private BackendApplication() {}

    public static void main(String[] args) throws Exception {
        RegorBackendApplication.main(args);
    }
}
