package br.com.devleo.partecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Cabeçalhos de proteção do navegador e o que um visitante sem login consegue (ou não) provocar. */
@IntegrationTest
class SecurityHardeningTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void acessoAnonimoNaoCriaSessaoNoBanco() throws Exception {
        Integer before = jdbc.queryForObject("select count(*) from spring_session", Integer.class);
        for (int i = 0; i < 5; i++) {
            MvcResult result = mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized()).andReturn();
            assertThat(result.getResponse().getCookie("SESSION")).isNull();
            assertThat(result.getRequest().getSession(false)).isNull();
        }
        assertThat(jdbc.queryForObject("select count(*) from spring_session", Integer.class)).isEqualTo(before);
    }

    @Test
    void paginasEApiMandamOsCabecalhosDeProtecao() throws Exception {
        for (String path : new String[] {"/pessoas", "/api/v1/me", "/assets/app-abc123.js"}) {
            mvc.perform(get(path))
                    .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                    .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                    .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                    .andExpect(header().string("Permissions-Policy", containsString("camera=()")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("X-Frame-Options", "DENY"));
        }
    }

    @Test
    void actuatorSoExpoeOHealthSemListarEndpoints() throws Exception {
        mvc.perform(get("/actuator")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
