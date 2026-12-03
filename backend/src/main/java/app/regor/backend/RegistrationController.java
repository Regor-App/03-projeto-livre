package app.regor.backend;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@RestController
@RequestMapping("/api/auth")
public class RegistrationController {
    private final RestClient auth;
    private final boolean configured;

    public RegistrationController(
            RestClient.Builder builder,
            @Value("${SUPABASE_URL:}") String url,
            @Value("${SUPABASE_PUBLISHABLE_KEY:}") String key) {
        configured = !url.isBlank() && !key.isBlank();
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        auth = builder.baseUrl(url).defaultHeader("apikey", key).requestFactory(factory).build();
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@RequestBody Registration input) {
        String name = input.displayName() == null ? "" : input.displayName().strip();
        String email = input.email() == null ? "" : input.email().strip();
        String password = input.password();

        if (name.isEmpty() || name.codePointCount(0, name.length()) > 60
                || email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || password == null || password.isBlank() || password.length() < 8) {
            return response(HttpStatus.BAD_REQUEST,
                    "Informe um nome de até 60 caracteres, um e-mail válido e uma senha com pelo menos 8 caracteres.");
        }

        if (!configured) {
            return response(HttpStatus.SERVICE_UNAVAILABLE, "Cadastro ainda não configurado.");
        }

        try {
            auth.post()
                    .uri("/auth/v1/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password, "data", Map.of("display_name", name)))
                    .retrieve()
                    .toBodilessEntity();
            return response(HttpStatus.ACCEPTED, "Solicitação recebida. Confira seu e-mail.");
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            if (status == 429) {
                return response(HttpStatus.TOO_MANY_REQUESTS, "Aguarde antes de tentar novamente.");
            }
            if (status == 400 || status == 422) {
                return response(HttpStatus.UNPROCESSABLE_ENTITY, "Não foi possível aceitar o cadastro.");
            }
            return response(HttpStatus.BAD_GATEWAY, "Serviço de cadastro indisponível.");
        } catch (RestClientException error) {
            return response(HttpStatus.BAD_GATEWAY, "Serviço de cadastro indisponível.");
        }
    }

    private static ResponseEntity<Map<String, String>> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }

    public record Registration(String displayName, String email, String password) {}
}