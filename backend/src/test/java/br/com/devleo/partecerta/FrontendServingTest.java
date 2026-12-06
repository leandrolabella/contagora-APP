package br.com.devleo.partecerta;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** O Spring serve o frontend na mesma origem da API (há um static/ de mentira em src/test/resources). */
@IntegrationTest
class FrontendServingTest {

    @Autowired
    MockMvc mvc;

    @Test
    void rotasDoReactCaemNoIndexSemCache() throws Exception {
        for (String path : new String[] {"/pessoas", "/compras/12/editar", "/redefinir-senha"}) {
            mvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<div id=\"root\">")))
                    .andExpect(header().string("Cache-Control", containsString("no-cache")));
        }
        // a raiz é a "welcome page" do Spring Boot, que encaminha para o index.html
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
    }

    @Test
    void assetsComHashFicamEmCacheLongo() throws Exception {
        mvc.perform(get("/assets/app-abc123.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=31536000")))
                .andExpect(header().string("Cache-Control", containsString("immutable")));
        mvc.perform(get("/assets/nao-existe.js")).andExpect(status().isNotFound());
        mvc.perform(get("/favicon-que-nao-existe.png")).andExpect(status().isNotFound());
    }

    @Test
    void apiDesconhecidaContinuaSendo404EmJsonEHealthResponde() throws Exception {
        ApiClient.anonymous(mvc).get("/api/v1/nao-existe").andExpect(status().is4xxClientError());
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
    }
}
