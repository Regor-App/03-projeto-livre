package app.regor.backend;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "app.regor.backend.bootstrap")
@Import({RegorBackendApplication.StandaloneConfiguration.class,
         RegorBackendApplication.DatabaseConfiguration.class})
public class RegorBackendApplication {

    public static void main(String[] args) throws Exception {
        var context = SpringApplication.run(RegorBackendApplication.class, args);
        String readyFile = System.getenv("REGOR_READY_FILE");
        if (readyFile != null && !readyFile.isBlank()) {
            var webContext = (ServletWebServerApplicationContext) context;
            Files.writeString(Path.of(readyFile), Integer.toString(webContext.getWebServer().getPort()));
        }
    }

    // The packaged desktop starts this mode without database credentials
    // or any privileged Supabase key.
    @Configuration(proxyBeanMethods = false)
    @Profile("!database")
    @Import({HealthController.class, RegistrationController.class})
    static class StandaloneConfiguration {}

    // Full server-side services are activated only with the database profile.
    // AuthController replaces the standalone registration route in this mode.
    @Configuration(proxyBeanMethods = false)
    @Profile("database")
    @EnableScheduling
    @ComponentScan(basePackageClasses = RegorBackendApplication.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
            classes = {RegorBackendApplication.class, StandaloneConfiguration.class,
                       DatabaseConfiguration.class, RegistrationController.class}))
    static class DatabaseConfiguration {}
}
