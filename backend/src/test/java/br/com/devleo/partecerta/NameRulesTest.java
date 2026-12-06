package br.com.devleo.partecerta;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Limites de tamanho e de caracteres em nomes de pessoas, do usuário e apelidos de cartão. */
@IntegrationTest
class NameRulesTest {

    @Autowired
    MockMvc mvc;

    @Test
    void nomeDePessoaAceitaLetrasESinaisDeNomeERecusaOResto() throws Exception {
        ApiClient lia = ApiClient.register(mvc, "Lia");

        // espaços repetidos viram um só
        lia.post("/api/v1/people", "{\"name\":\"  Maria   d'Ávila-Souza Jr. \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Maria d'Ávila-Souza Jr."));

        for (String bad : new String[] {"'select * from tables", ";DROP TABLE", "<b>Ana</b>", "João 2", "A", "😀 Ana",
                "A".repeat(41)}) {
            lia.post("/api/v1/people", "{\"name\":\"" + bad + "\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("name"));
        }
        lia.post("/api/v1/people", "{\"name\":\"" + "A".repeat(40) + "\"}").andExpect(status().isCreated());

        long id = ApiClient.id(lia.post("/api/v1/people", "{\"name\":\"Nicole\"}"));
        lia.put("/api/v1/people/" + id, "{\"name\":\"Nicole;--\"}").andExpect(status().isBadRequest());

        ApiClient.anonymous(mvc).register("x", "x-" + System.nanoTime() + "@example.com", "senha-boa-123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("O nome precisa ter pelo menos 2 letras."));
    }

    @Test
    void apelidoDeCartaoAceitaNumerosESinaisComunsERecusaOResto() throws Exception {
        ApiClient leo = ApiClient.register(mvc, "Leo");
        String card = "{\"nickname\":\"%s\",\"brand\":\"VISA\",\"closingDay\":1,\"dueDay\":10}";

        leo.post("/api/v1/cards", card.formatted("C6")).andExpect(status().isCreated());
        leo.post("/api/v1/cards", card.formatted("Itaú (mãe) & Cia/2 +"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nickname").value("Itaú (mãe) & Cia/2 +"));

        for (String bad : new String[] {"<script>", "-Nubank", "X", "Nu;bank", "N".repeat(31)}) {
            leo.post("/api/v1/cards", card.formatted(bad))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("nickname"));
        }
    }
}
