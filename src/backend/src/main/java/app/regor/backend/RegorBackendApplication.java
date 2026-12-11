package app.regor.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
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

    public static void main(String[] args) {
        SpringApplication.run(RegorBackendApplication.class, args);
    }

    // Standalone mode runs without database credentials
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
