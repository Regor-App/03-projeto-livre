package app.regor.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
public class RegorBackendApplication {

    public static void main(String[] args) throws Exception {

        var context = SpringApplication.run(
                RegorBackendApplication.class, args
        );

        String readyFile = System.getenv("REGOR_READY_FILE");

        if (readyFile != null && !readyFile.isBlank()) {
            var webContext =
                    (ServletWebServerApplicationContext) context;

            int port = webContext.getWebServer().getPort();

            Files.writeString(
                    Path.of(readyFile),
                    Integer.toString(port)
            );
        }
    }
}