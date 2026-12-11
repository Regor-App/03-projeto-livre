package app.regor.desktop;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;

final class SupabaseOnboarding {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SupabaseAuth auth;
    private final SupabaseAuth.Session session;

    SupabaseOnboarding(SupabaseAuth auth, SupabaseAuth.Session session) {
        this.auth = auth;
        this.session = session;
    }

    static int age(LocalDate birth, LocalDate today) {
        if (birth == null || birth.isAfter(today)) throw new IllegalArgumentException("Informe uma data válida.");
        int years = Period.between(birth, today).getYears();
        if (years < 13 || years > 120) throw new IllegalArgumentException("Informe uma data válida. O Regor é destinado a pessoas a partir de 13 anos.");
        return years;
    }

    CompletableFuture<Void> finish(String name, LocalDate birth, String gender, String goal,
            List<String> habits, List<String> interests, List<String> photos) {
        try {
            age(birth, LocalDate.now());
            if (!AuthValidation.isDisplayName(name)) throw new IllegalArgumentException("Informe um nome de exibição válido.");
            var payload = Map.of("display_name_input",name.strip(),"birth_date_input",birth.toString(),
                "gender_input",gender,"goal_input",goal,"habits_input",List.copyOf(habits),
                "interests_input",List.copyOf(interests),"photos_input",List.copyOf(photos));
            var body = JSON.writeValueAsString(payload);
            return SupabaseAuth.sendAsync(request("onboarding_finish").header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build()).thenAccept(response -> {
                    if (!"true".equals(check(response).strip()))
                        throw new IllegalStateException("Não foi possível concluir o perfil. Confira os dados ou tente entrar novamente.");
                });
        } catch (JsonProcessingException | IllegalArgumentException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    CompletableFuture<OptionalInt> ownAge() {
        return SupabaseAuth.sendAsync(request("onboarding_own").GET().build()).thenApply(response -> {
            try {
                var rows = JSON.readTree(check(response));
                if (rows == null || !rows.isArray() || rows.size()>1) throw new IllegalArgumentException();
                if (rows.isEmpty()) return OptionalInt.empty();
                var years = rows.get(0).path("age_years");
                if (!years.isIntegralNumber() || years.asInt()<13 || years.asInt()>120) throw new IllegalArgumentException();
                return OptionalInt.of(years.asInt());
            } catch (JsonProcessingException | IllegalArgumentException error) {
                throw new IllegalStateException("Não foi possível carregar os dados privados do perfil.",error);
            }
        });
    }

    private HttpRequest.Builder request(String rpc) {
        return auth.request("/rest/v1/rpc/"+rpc).header("Authorization","Bearer "+session.accessToken());
    }

    private static String check(HttpResponse<String> response) {
        if(response.statusCode()==401) throw new IllegalStateException("Sua sessão expirou. Entre novamente.");
        if(response.statusCode()<200 || response.statusCode()>=300)
            throw new IllegalStateException("Não foi possível salvar ou carregar os dados do perfil.");
        return response.body();
    }
}
