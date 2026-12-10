package br.com.devleo.partecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;

/** "Lembrar de mim": o cookie de sessão fica gravado no aparelho depois de fechar o navegador. */
@IntegrationTest
class RememberMeTest {

    private static final int DAY = (int) Duration.ofDays(1).toSeconds();

    @Autowired
    MockMvc mvc;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void semLembrarOCookieSomeAoFecharONavegador() throws Exception {
        String email = ApiClient.register(mvc, "Visita").email();
        ApiClient visita = ApiClient.anonymous(mvc);
        visita.login(email, ApiClient.PASSWORD).andExpect(status().isOk());
        assertThat(visita.session().getMaxAge()).isNegative();
        assertThat(sessionsOf(email, 90 * DAY)).isZero();
    }

    @Test
    void lembrarGravaOCookieESairDaContaOApaga() throws Exception {
        String email = ApiClient.register(mvc, "Lembrada").email();
        ApiClient celular = ApiClient.anonymous(mvc);
        celular.loginRemembered(email, ApiClient.PASSWORD).andExpect(status().isOk());
        Cookie cookie = celular.session();
        assertThat(cookie.getMaxAge()).isGreaterThan(90 * DAY);
        assertThat(sessionsOf(email, 90 * DAY)).isOne();
        celular.get("/api/v1/me").andExpect(status().isOk());

        celular.post("/api/v1/auth/logout", "").andExpect(status().isNoContent());
        assertThat(celular.session()).isNull();
        mvc.perform(get("/api/v1/me").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void comDuasEtapasSoLembraDepoisDoCodigo() throws Exception {
        ApiClient conta = ApiClient.register(mvc, "Dupla");
        String email = conta.email();
        conta.post("/api/v1/me/2fa/setup", "{}");
        conta.post("/api/v1/me/2fa/enable", "{\"code\":\"%s\"}".formatted(mailer.lastCode(email)))
                .andExpect(status().isOk());

        ApiClient celular = ApiClient.anonymous(mvc);
        celular.loginRemembered(email, ApiClient.PASSWORD).andExpect(status().isAccepted());
        assertThat(celular.session().getMaxAge()).isNegative();
        celular.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(mailer.lastCode(email)))
                .andExpect(status().isOk());
        assertThat(celular.session().getMaxAge()).isGreaterThan(90 * DAY);

        // trocar a senha em outro aparelho derruba também o acesso lembrado
        conta.put("/api/v1/me/password", "{\"currentPassword\":\"%s\",\"newPassword\":\"nova-senha-456\"}"
                .formatted(ApiClient.PASSWORD)).andExpect(status().isNoContent());
        celular.get("/api/v1/me").andExpect(status().isUnauthorized());
    }

    @Test
    void entrarSemLembrarPorCimaDeSessaoLembradaVoltaAoPrazoComum() throws Exception {
        ApiClient celular = ApiClient.register(mvc, "Indecisa");
        String email = celular.email();
        celular.loginRemembered(email, ApiClient.PASSWORD).andExpect(status().isOk());
        celular.login(email, ApiClient.PASSWORD).andExpect(status().isOk());
        assertThat(celular.session().getMaxAge()).isNegative();
        assertThat(sessionsOf(email, 90 * DAY)).isZero();
        assertThat(sessionsOf(email, 30 * DAY)).isOne();
    }

    @Test
    void usoDiarioNaoEstendeOLoginAlemDe180Dias() throws Exception {
        ApiClient celular = ApiClient.register(mvc, "Assidua");
        String email = celular.email();
        celular.loginRemembered(email, ApiClient.PASSWORD).andExpect(status().isOk());
        // sessão aberta antes da regra: sem a marca do início, vale a data de criação
        jdbc.update("delete from spring_session_attributes where attribute_name like '%STARTED_AT' and session_primary_id"
                + " in (select primary_id from spring_session where principal_name = ?)", email);
        celular.get("/api/v1/me").andExpect(status().isOk());

        Cookie cookie = celular.session();
        jdbc.update("update spring_session set creation_time = creation_time - ? where principal_name = ?",
                Duration.ofDays(181).toMillis(), email);
        mvc.perform(get("/api/v1/me").cookie(cookie)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from spring_session where principal_name = ?",
                Integer.class, email)).isZero();
    }

    @Test
    void ativarDuasEtapasDerrubaOsOutrosAparelhosECopiasDoCookie() throws Exception {
        ApiClient celular = ApiClient.register(mvc, "Prudente");
        String email = celular.email();
        celular.loginRemembered(email, ApiClient.PASSWORD).andExpect(status().isOk());
        ApiClient notebook = ApiClient.anonymous(mvc);
        notebook.loginRemembered(email, ApiClient.PASSWORD).andExpect(status().isOk());
        Cookie copia = celular.session();

        celular.post("/api/v1/me/2fa/setup", "{}");
        celular.post("/api/v1/me/2fa/enable", "{\"code\":\"%s\"}".formatted(mailer.lastCode(email)))
                .andExpect(status().isOk());

        notebook.get("/api/v1/me").andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").cookie(copia)).andExpect(status().isUnauthorized());
        celular.get("/api/v1/me").andExpect(status().isOk());
    }

    @Test
    void trocarASenhaInvalidaCopiaDoCookieDesteAparelho() throws Exception {
        for (boolean remember : new boolean[] {true, false}) {
            ApiClient celular = ApiClient.register(mvc, "Copiada");
            String email = celular.email();
            (remember ? celular.loginRemembered(email, ApiClient.PASSWORD) : celular.login(email, ApiClient.PASSWORD))
                    .andExpect(status().isOk());
            Cookie copia = celular.session();

            celular.put("/api/v1/me/password", "{\"currentPassword\":\"%s\",\"newPassword\":\"nova-senha-456\"}"
                    .formatted(ApiClient.PASSWORD)).andExpect(status().isNoContent());

            mvc.perform(get("/api/v1/me").cookie(copia)).andExpect(status().isUnauthorized());
            celular.get("/api/v1/me").andExpect(status().isOk());
            // trocar o id não muda a escolha de lembrar
            assertThat(celular.session().getMaxAge() > 0).isEqualTo(remember);
        }
    }

    private int sessionsOf(String email, int maxInactiveSeconds) {
        return jdbc.queryForObject(
                "select count(*) from spring_session where principal_name = ? and max_inactive_interval = ?",
                Integer.class, email, maxInactiveSeconds);
    }
}
