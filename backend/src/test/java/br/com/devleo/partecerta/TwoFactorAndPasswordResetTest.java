package br.com.devleo.partecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Esqueci minha senha e verificação em duas etapas por e-mail. */
@IntegrationTest
class TwoFactorAndPasswordResetTest {

    private static final String NEW_PASSWORD = "outra-senha-forte-456";

    @Autowired
    MockMvc mvc;

    @Autowired
    RecordingMailer mailer;

    @Test
    void esqueciMinhaSenhaMandaLinkQueTrocaASenhaEDerrubaAsSessoes() throws Exception {
        ApiClient logado = ApiClient.register(mvc, "Esquecida");
        String email = logado.email();
        ApiClient anonimo = ApiClient.anonymous(mvc);

        // e-mail sem conta: mesma resposta, nenhum envio
        String ninguem = "ninguem-" + UUID.randomUUID() + "@example.com";
        anonimo.post("/api/v1/auth/password/forgot", "{\"email\":\"%s\"}".formatted(ninguem))
                .andExpect(status().isNoContent());
        assertThat(mailer.to(ninguem)).isEmpty();

        anonimo.post("/api/v1/auth/password/forgot", "{\"email\":\"%s\"}".formatted(email.toUpperCase()))
                .andExpect(status().isNoContent());
        String token = mailer.lastResetToken(email);
        assertThat(mailer.last(email).text()).contains("http://app.test/redefinir-senha?token=");

        anonimo.post("/api/v1/auth/password/reset", "{\"token\":\"%s\",\"newPassword\":\"curta\"}".formatted(token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        anonimo.post("/api/v1/auth/password/reset",
                "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, NEW_PASSWORD))
                .andExpect(status().isNoContent());

        // a sessão que estava aberta caiu; a senha antiga não entra mais; a nova entra
        logado.get("/api/v1/me").andExpect(status().isUnauthorized());
        ApiClient.anonymous(mvc).login(email, ApiClient.PASSWORD).andExpect(status().isUnauthorized());
        ApiClient.anonymous(mvc).login(email, NEW_PASSWORD).andExpect(status().isOk());

        // o link só vale uma vez
        anonimo.post("/api/v1/auth/password/reset",
                "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, "mais-uma-senha-789"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
    }

    @Test
    void pedirOutroLinkInvalidaOAnterior() throws Exception {
        String email = ApiClient.register(mvc, "Duas").email();
        ApiClient anonimo = ApiClient.anonymous(mvc);
        anonimo.post("/api/v1/auth/password/forgot", "{\"email\":\"%s\"}".formatted(email));
        String primeiro = mailer.lastResetToken(email);
        anonimo.post("/api/v1/auth/password/forgot", "{\"email\":\"%s\"}".formatted(email));
        String segundo = mailer.lastResetToken(email);

        anonimo.post("/api/v1/auth/password/reset",
                "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(primeiro, NEW_PASSWORD))
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
        anonimo.post("/api/v1/auth/password/reset",
                "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(segundo, NEW_PASSWORD))
                .andExpect(status().isNoContent());
    }

    @Test
    void verificacaoEmDuasEtapasPedeCodigoNoLogin() throws Exception {
        ApiClient conta = ApiClient.register(mvc, "Segura");
        String email = conta.email();
        conta.get("/api/v1/me").andExpect(jsonPath("$.twoFactorEnabled").value(false));

        // ativar: código enviado por e-mail confirma que a caixa recebe
        conta.post("/api/v1/me/2fa/setup", "{}").andExpect(status().isNoContent());
        String code = mailer.lastCode(email);
        conta.post("/api/v1/me/2fa/enable", "{\"code\":\"%s\"}".formatted(other(code)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_CODE"));
        conta.post("/api/v1/me/2fa/enable", "{\"code\":\"%s\"}".formatted(code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFactorEnabled").value(true));
        conta.post("/api/v1/me/2fa/setup", "{}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TWO_FACTOR_ALREADY_ENABLED"));

        // login: senha certa ainda não basta
        ApiClient celular = ApiClient.anonymous(mvc);
        celular.login(email, ApiClient.PASSWORD)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.twoFactorRequired").value(true))
                .andExpect(jsonPath("$.emailHint").value(org.hamcrest.Matchers.startsWith("se***")));
        celular.get("/api/v1/me").andExpect(status().isUnauthorized());
        celular.get("/api/v1/cards").andExpect(status().isUnauthorized());

        String loginCode = mailer.lastCode(email);
        celular.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(other(loginCode)))
                .andExpect(jsonPath("$.code").value("INVALID_CODE"));
        celular.post("/api/v1/auth/login/2fa", "{\"code\":\"12\"}")
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        celular.post("/api/v1/auth/login/2fa", "{\"code\":\" %s \"}".formatted(loginCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
        celular.get("/api/v1/cards").andExpect(status().isOk());
        // o código já foi usado
        ApiClient.anonymous(mvc).post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(loginCode))
                .andExpect(jsonPath("$.code").value("LOGIN_EXPIRED"));

        // desativar exige a senha
        conta.post("/api/v1/me/2fa/disable", "{\"password\":\"errada-123456\"}")
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        conta.post("/api/v1/me/2fa/disable", "{\"password\":\"%s\"}".formatted(ApiClient.PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFactorEnabled").value(false));
        ApiClient.anonymous(mvc).login(email, ApiClient.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void codigoDeixaDeValerDepoisDeCincoErrosEReenviarMandaOutro() throws Exception {
        ApiClient conta = ApiClient.register(mvc, "Teimosa");
        String email = conta.email();
        conta.post("/api/v1/me/2fa/setup", "{}");
        conta.post("/api/v1/me/2fa/enable", "{\"code\":\"%s\"}".formatted(mailer.lastCode(email)));

        ApiClient atacante = ApiClient.anonymous(mvc);
        atacante.login(email, ApiClient.PASSWORD).andExpect(status().isAccepted());
        String code = mailer.lastCode(email);
        for (int i = 0; i < 4; i++) {
            atacante.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(other(code)))
                    .andExpect(jsonPath("$.code").value("INVALID_CODE"));
        }
        atacante.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(other(code)))
                .andExpect(jsonPath("$.code").value("CODE_EXPIRED"));
        // nem o código certo serve mais
        atacante.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(code))
                .andExpect(jsonPath("$.code").value("CODE_EXPIRED"));

        atacante.post("/api/v1/auth/login/2fa/resend", "{}").andExpect(status().isNoContent());
        String novo = mailer.lastCode(email);
        atacante.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(novo)).andExpect(status().isOk());
    }

    @Test
    void codigoDoLoginSoFuncionaNaSessaoQueAcertouASenha() throws Exception {
        ApiClient conta = ApiClient.register(mvc, "Cuidadosa");
        String email = conta.email();
        conta.post("/api/v1/me/2fa/setup", "{}");
        conta.post("/api/v1/me/2fa/enable", "{\"code\":\"%s\"}".formatted(mailer.lastCode(email)));

        ApiClient.anonymous(mvc).login(email, ApiClient.PASSWORD).andExpect(status().isAccepted());
        String code = mailer.lastCode(email);
        ApiClient outro = ApiClient.anonymous(mvc);
        outro.post("/api/v1/auth/login/2fa", "{\"code\":\"%s\"}".formatted(code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("LOGIN_EXPIRED"));
        outro.post("/api/v1/auth/login/2fa/resend", "{}").andExpect(jsonPath("$.code").value("LOGIN_EXPIRED"));
    }

    @Test
    void codigoColadoComEspacosTambemValeEOEmailVaiEmHtmlETexto() throws Exception {
        ApiClient conta = ApiClient.register(mvc, "Espaçosa");
        String email = conta.email();
        conta.post("/api/v1/me/2fa/setup", "{}").andExpect(status().isNoContent());
        RecordingMailer.Message mail = mailer.last(email);
        String code = mailer.lastCode(email);
        assertThat(mail.html()).contains(">" + code + "<").contains("Confirme que este e-mail é seu");
        assertThat(mail.text()).contains("    " + code);

        String spaced = code.substring(0, 3) + " " + code.substring(3);
        conta.post("/api/v1/me/2fa/enable", "{\"code\":\" %s \"}".formatted(spaced))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFactorEnabled").value(true));
    }

    /** Um código diferente do certo. */
    private static String other(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }
}
