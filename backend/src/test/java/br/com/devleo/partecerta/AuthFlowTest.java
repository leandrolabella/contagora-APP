package br.com.devleo.partecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;

@IntegrationTest
class AuthFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void cadastroJaEntraNaContaESenhaFicaComHash() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        assertThat(ana.session()).isNotNull();

        ana.get("/api/v1/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana"))
                .andExpect(jsonPath("$.email").value(ana.email()));

        String hash = jdbc.queryForObject("select password_hash from users where email = ?", String.class, ana.email());
        assertThat(hash).startsWith("{bcrypt}").doesNotContain(ApiClient.PASSWORD);
    }

    @Test
    void emailDuplicadoIgnoraMaiusculas() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        ApiClient.anonymous(mvc).register("Outra", ana.email().toUpperCase(), ApiClient.PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_IN_USE"));
    }

    @Test
    void senhaCurtaEhRecusada() throws Exception {
        ApiClient.anonymous(mvc).register("Bia", "bia-curta@example.com", "1234567")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void loginComSenhaErradaNaoDizSeOEmailExiste() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        ApiClient.anonymous(mvc).login(ana.email(), "senha-errada-xyz")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        ApiClient.anonymous(mvc).login("ninguem@example.com", "qualquer-coisa")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void loginLogoutEAcessoSemSessao() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");

        ApiClient notebook = ApiClient.anonymous(mvc);
        notebook.login(ana.email().toUpperCase(), ApiClient.PASSWORD).andExpect(status().isOk());
        Cookie session = notebook.session();
        assertThat(session).isNotNull();
        notebook.get("/api/v1/me").andExpect(status().isOk());

        notebook.post("/api/v1/auth/logout", "").andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me").cookie(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mvc.perform(get("/api/v1/cards")).andExpect(status().isUnauthorized());
    }

    @Test
    void escritaSemTokenCsrfEhBloqueada() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        ana.postWithoutCsrf("/api/v1/people", "{\"name\":\"Mãe\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void cookieDeSessaoAdulteradoViraNaoAutenticadoENao500() throws Exception {
        String comByteNulo = Base64.getEncoder().encodeToString("abc\u0000def".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get("/api/v1/me").cookie(new Cookie("SESSION", comByteNulo))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").cookie(new Cookie("SESSION", "%%%"))).andExpect(status().isUnauthorized());
    }

    @Test
    void trocarSenhaEncerraAsOutrasSessoes() throws Exception {
        ApiClient celular = ApiClient.register(mvc, "Ana");
        ApiClient outro = ApiClient.anonymous(mvc);
        outro.login(celular.email(), ApiClient.PASSWORD).andExpect(status().isOk());
        Cookie notebook = outro.session();

        celular.put("/api/v1/me/password", "{\"currentPassword\":\"errada-123\",\"newPassword\":\"nova-senha-456\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));

        celular.put("/api/v1/me/password",
                        "{\"currentPassword\":\"%s\",\"newPassword\":\"nova-senha-456\"}".formatted(ApiClient.PASSWORD))
                .andExpect(status().isNoContent());

        celular.get("/api/v1/me").andExpect(status().isOk());                                  // sessão atual segue
        mvc.perform(get("/api/v1/me").cookie(notebook)).andExpect(status().isUnauthorized());   // a outra caiu
        ApiClient.anonymous(mvc).login(celular.email(), ApiClient.PASSWORD).andExpect(status().isUnauthorized());
        ApiClient.anonymous(mvc).login(celular.email(), "nova-senha-456").andExpect(status().isOk());
    }

    @Test
    void csrfEndpointEntregaOToken() throws Exception {
        mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"));
    }
}
