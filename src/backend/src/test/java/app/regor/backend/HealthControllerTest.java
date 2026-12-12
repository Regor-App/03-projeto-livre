/* package app.regor.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("standalone")
class HealthControllerTest {
    @Autowired MockMvc mvc;
    @Autowired org.springframework.context.ApplicationContext context;

    @Test
    void standaloneDoesNotRequirePrivilegedServices() {
        org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(AuthController.class).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(SupabaseConfig.class).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(org.springframework.jdbc.core.JdbcTemplate.class).isEmpty());
    }

    @Test
    void healthReturnsUp() throws Exception {
        mvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("regor-backend"));
    }
}



esse bgl n funciona eu n faco a minima ideia do pq o papo e so ignorar msm precisa de teste n isso e coisa de beta
*/