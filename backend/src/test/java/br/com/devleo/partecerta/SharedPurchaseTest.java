package br.com.devleo.partecerta;

import static br.com.devleo.partecerta.ApiClient.id;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Compra dividida entre várias pessoas, em partes iguais. */
@IntegrationTest
class SharedPurchaseTest {

    @Autowired
    MockMvc mvc;

    @Test
    void divideEmPartesIguaisComOsCentavosParaOPrimeiro() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        long bia = id(ana.post("/api/v1/people", "{\"name\":\"Bia\"}"));
        long caio = id(ana.post("/api/v1/people", "{\"name\":\"Caio\"}"));
        long owner = ownerId(ana);
        long cardId = id(ana.post("/api/v1/cards",
                "{\"nickname\":\"Nubank\",\"brand\":\"VISA\",\"closingDay\":28,\"dueDay\":8}"));

        // mercado de R$ 100 em 2x entre Ana (dona), Bia e Caio; a ordem enviada não importa
        long purchaseId = id(ana.post("/api/v1/cards/" + cardId + "/purchases", """
                {"personIds": [%d, %d, %d, %d], "description": "Mercado", "totalAmount": 100.00,
                 "installmentCount": 2, "purchaseDate": "2026-03-10"}""".formatted(caio, bia, owner, caio))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.people.length()").value(3))
                .andExpect(jsonPath("$.people[0].name").value("Ana"))
                .andExpect(jsonPath("$.people[0].owner").value(true))
                .andExpect(jsonPath("$.people[0].amount").value(33.34))
                .andExpect(jsonPath("$.people[1].name").value("Bia"))
                .andExpect(jsonPath("$.people[1].amount").value(33.33))
                .andExpect(jsonPath("$.people[2].name").value("Caio"))
                .andExpect(jsonPath("$.people[2].amount").value(33.33)));

        // abril: parcela 1 de R$ 50,00 -> 16,67 + 16,67 + 16,66 (a sobra de 2 centavos vai para Ana e Bia)
        ana.get("/api/v1/statements/2026-04")
                .andExpect(jsonPath("$.total").value(50.00))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].amount").value(50.00))
                .andExpect(jsonPath("$.items[0].shares.length()").value(3))
                .andExpect(jsonPath("$.items[0].shares[0].amount").value(16.67))
                .andExpect(jsonPath("$.people[0].name").value("Ana"))
                .andExpect(jsonPath("$.people[0].total").value(16.67))
                .andExpect(jsonPath("$.people[1].total").value(16.67))
                .andExpect(jsonPath("$.people[2].total").value(16.66));

        // maio: a sobra continua de onde parou (Caio, depois Ana); somando, Ana 33,34, Bia 33,33, Caio 33,33
        ana.get("/api/v1/statements/2026-05")
                .andExpect(jsonPath("$.people[0].total").value(16.67))
                .andExpect(jsonPath("$.people[1].total").value(16.66))
                .andExpect(jsonPath("$.people[2].total").value(16.67));

        // quem está numa compra dividida não pode ser removido
        ana.delete("/api/v1/people/" + caio).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERSON_HAS_PURCHASES"));

        // edição: tira o Caio; volta a ter só duas pessoas
        ana.put("/api/v1/purchases/" + purchaseId, """
                {"cardId": %d, "personIds": [%d, %d], "description": "Mercado", "totalAmount": 100.00,
                 "installmentCount": 2, "purchaseDate": "2026-03-10"}""".formatted(cardId, owner, bia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.people.length()").value(2))
                .andExpect(jsonPath("$.people[1].amount").value(50.00));
        ana.delete("/api/v1/people/" + caio).andExpect(status().isNoContent());

        // PDF: cada pessoa vê a parte dela e com quantos dividiu
        byte[] pdf = ana.get("/api/v1/statements/2026-04/report.pdf").andReturn().getResponse().getContentAsByteArray();
        String text;
        try (PdfReader reader = new PdfReader(pdf)) {
            text = new PdfTextExtractor(reader).getTextFromPage(1).replace('\u00a0', ' ').replaceAll("\\s+", " ");
        }
        assertThat(text).contains("dividida entre 2 pessoas", "R$ 25,00", "R$ 50,00");
    }

    @Test
    void recusaPessoaDeOutroUsuarioEValorPequenoDemais() throws Exception {
        ApiClient leo = ApiClient.register(mvc, "Leo");
        long irma = id(leo.post("/api/v1/people", "{\"name\":\"Irmã\"}"));
        long cardId = id(leo.post("/api/v1/cards",
                "{\"nickname\":\"Inter\",\"brand\":\"ELO\",\"closingDay\":1,\"dueDay\":10}"));
        ApiClient outro = ApiClient.register(mvc, "Outro");
        long deOutro = id(outro.post("/api/v1/people", "{\"name\":\"Fulano\"}"));

        leo.post("/api/v1/cards/" + cardId + "/purchases", """
                {"personIds": [%d, %d], "description": "X", "totalAmount": 10, "purchaseDate": "2026-06-01"}"""
                .formatted(irma, deOutro))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));

        // R$ 0,03 em 2x entre 2 pessoas: falta centavo para todo mundo
        leo.post("/api/v1/cards/" + cardId + "/purchases", """
                {"personIds": [%d, %d], "description": "X", "totalAmount": 0.03, "installmentCount": 2,
                 "purchaseDate": "2026-06-01"}""".formatted(irma, ownerId(leo)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AMOUNT_TOO_SMALL"));
    }

    private static long ownerId(ApiClient client) throws Exception {
        String json = client.get("/api/v1/people").andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.<java.util.List<Object>>read(json, "$[?(@.owner == true)].id").get(0))
                .longValue();
    }
}
