package br.com.devleo.partecerta;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** O limite de tentativas vale também para a rota escrita com caracteres codificados (%6C = "l"). */
@IntegrationTest
@TestPropertySource(properties = {"partecerta.rate-limit.enabled=true", "partecerta.rate-limit.auth-per-minute=3"})
class AuthRateLimitTest {

    @Autowired
    MockMvc mvc;

    @Test
    void rotaCodificadaNaoDribla() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/auth/login").with(r -> { r.setRemoteAddr("203.0.113.9"); return r; })
                    .contentType(MediaType.APPLICATION_JSON).content("{}"));
        }
        mvc.perform(post(URI.create("/api/v1/auth/%6Cogin")).with(r -> { r.setRemoteAddr("203.0.113.9"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }
}
