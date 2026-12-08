package br.com.devleo.partecerta;

import static br.com.devleo.partecerta.ApiClient.id;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Cobranças recorrentes: assinaturas sem prazo e mensalidades com prazo, entrando nas faturas de cada mês. */
@IntegrationTest
class RecurringChargeTest {

    @Autowired
    MockMvc mvc;

    @Test
    void assinaturaSemPrazoEntraEmTodaFaturaComHistoricoDeValorEEncerramento() throws Exception {
        ApiClient leo = ApiClient.register(mvc, "Leo");
        // fecha dia 28, vence dia 8: cobrança no dia 10/03 cai na fatura de abril
        long cardId = id(leo.post("/api/v1/cards",
                "{\"nickname\":\"Nubank\",\"brand\":\"MASTERCARD\",\"closingDay\":28,\"dueDay\":8}"));

        long spotify = id(leo.post("/api/v1/cards/" + cardId + "/recurring", """
                {"description": "Spotify", "amount": 21.90, "startDate": "2026-03-10"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstMonth").value("2026-04"))
                .andExpect(jsonPath("$.chargeCount").value(nullValue()))
                .andExpect(jsonPath("$.lastMonth").value(nullValue()))
                .andExpect(jsonPath("$.people[0].name").value("Leo"))
                .andExpect(jsonPath("$.prices", hasSize(1))));
        String url = "/api/v1/recurring/" + spotify;
        String statement = "/api/v1/cards/" + cardId + "/statements/";

        leo.get(statement + "2026-03").andExpect(jsonPath("$.items", hasSize(0)));
        leo.get(statement + "2026-04")
                .andExpect(jsonPath("$.total").value(21.90))
                .andExpect(jsonPath("$.items[0].recurringId").value(spotify))
                .andExpect(jsonPath("$.items[0].purchaseId").value(nullValue()))
                .andExpect(jsonPath("$.items[0].purchaseDate").value("2026-03-10"))
                .andExpect(jsonPath("$.items[0].installmentNumber").value(1))
                .andExpect(jsonPath("$.items[0].installmentCount").value(0));
        // o PDF do acerto também traz a cobrança
        leo.get("/api/v1/statements/2026-04/report.pdf").andExpect(status().isOk());
        // sem prazo: continua cobrando anos depois
        leo.get("/api/v1/statements/2028-01")
                .andExpect(jsonPath("$.items[0].installmentNumber").value(22))
                .andExpect(jsonPath("$.items[0].purchaseDate").value("2027-12-10"));

        // reajuste a partir de junho: abril e maio ficam como estavam
        leo.post(url + "/prices", "{\"fromMonth\": \"2026-06\", \"amount\": 23.90}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prices", hasSize(2)));
        leo.get(statement + "2026-05").andExpect(jsonPath("$.total").value(21.90));
        leo.get(statement + "2026-06").andExpect(jsonPath("$.total").value(23.90));
        leo.get(statement + "2027-06").andExpect(jsonPath("$.total").value(23.90));

        // cancelada: agosto é a última fatura cobrada
        leo.put(url + "/end", "{\"lastMonth\": \"2026-08\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastMonth").value("2026-08"));
        leo.get(statement + "2026-08").andExpect(jsonPath("$.items", hasSize(1)));
        leo.get(statement + "2026-09").andExpect(jsonPath("$.items", hasSize(0)));

        // reativada
        leo.put(url + "/end", "{\"lastMonth\": null}").andExpect(jsonPath("$.lastMonth").value(nullValue()));
        leo.get(statement + "2026-09").andExpect(jsonPath("$.items", hasSize(1)));

        // desfazer o reajuste volta ao valor inicial
        long priceId = Long.parseLong(JsonPath.read(
                leo.get(url).andReturn().getResponse().getContentAsString(), "$.prices[1].id").toString());
        leo.delete(url + "/prices/" + priceId).andExpect(status().isOk()).andExpect(jsonPath("$.prices", hasSize(1)));
        leo.get(statement + "2026-06").andExpect(jsonPath("$.total").value(21.90));

        leo.get("/api/v1/recurring").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].cardNickname").value("Nubank"));
    }

    @Test
    void mensalidadeComPrazoDivididaEntrePessoasParaNaUltimaCobranca() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        long ownerId = Long.parseLong(JsonPath.read(
                ana.get("/api/v1/people").andReturn().getResponse().getContentAsString(), "$[0].id").toString());
        long irmaId = id(ana.post("/api/v1/people", "{\"name\":\"Irmã\"}"));
        long cardId = id(ana.post("/api/v1/cards",
                "{\"nickname\":\"Itaú\",\"brand\":\"VISA\",\"closingDay\":5,\"dueDay\":15}"));

        // fecha 05, vence 15: cobrança em 03/02 entra na fatura de fevereiro; 3 cobranças -> fev, mar, abr
        long curso = id(ana.post("/api/v1/cards/" + cardId + "/recurring", """
                {"description": "Curso de inglês", "amount": 100.01, "startDate": "2026-02-03",
                 "chargeCount": 3, "personIds": [%d, %d]}""".formatted(ownerId, irmaId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstMonth").value("2026-02"))
                .andExpect(jsonPath("$.lastMonth").value("2026-04")));

        String statement = "/api/v1/statements/";
        // o centavo que sobra faz rodízio: primeiro para a dona, depois para a irmã
        ana.get(statement + "2026-02")
                .andExpect(jsonPath("$.items[0].installmentCount").value(3))
                .andExpect(jsonPath("$.people[0].total").value(50.01))
                .andExpect(jsonPath("$.people[1].total").value(50.00));
        ana.get(statement + "2026-03")
                .andExpect(jsonPath("$.items[0].installmentNumber").value(2))
                .andExpect(jsonPath("$.people[0].total").value(50.00))
                .andExpect(jsonPath("$.people[1].total").value(50.01));
        ana.get(statement + "2026-04").andExpect(jsonPath("$.items[0].installmentNumber").value(3));
        ana.get(statement + "2026-05").andExpect(jsonPath("$.items", hasSize(0)));

        // cartão e pessoa em uso não podem ser removidos
        ana.delete("/api/v1/cards/" + cardId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CARD_HAS_RECURRING"));
        ana.delete("/api/v1/people/" + irmaId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERSON_HAS_RECURRING"));

        String url = "/api/v1/recurring/" + curso;
        // regras: valor e encerramento não podem ser antes da primeira cobrança; o valor inicial não sai
        ana.post(url + "/prices", "{\"fromMonth\": \"2026-01\", \"amount\": 90}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRICE_BEFORE_START"));
        ana.put(url + "/end", "{\"lastMonth\": \"2026-01\"}")
                .andExpect(jsonPath("$.code").value("END_BEFORE_START"));
        ana.put(url + "/end", "{\"lastMonth\": \"2026-13\"}").andExpect(status().isBadRequest());
        long firstPrice = Long.parseLong(JsonPath.read(
                ana.get(url).andReturn().getResponse().getContentAsString(), "$.prices[0].id").toString());
        ana.delete(url + "/prices/" + firstPrice).andExpect(jsonPath("$.code").value("FIRST_PRICE"));

        // editar a data da primeira cobrança leva o valor junto
        ana.put(url, """
                {"cardId": %d, "description": "Curso de inglês", "startDate": "2026-03-03", "chargeCount": 2,
                 "personIds": [%d]}""".formatted(cardId, irmaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstMonth").value("2026-03"))
                .andExpect(jsonPath("$.lastMonth").value("2026-04"))
                .andExpect(jsonPath("$.prices[0].fromMonth").value("2026-03"))
                .andExpect(jsonPath("$.people", hasSize(1)));
        ana.get(statement + "2026-02").andExpect(jsonPath("$.items", hasSize(0)));

        // outro usuário não enxerga nem mexe
        ApiClient bruno = ApiClient.register(mvc, "Bruno");
        bruno.get(url).andExpect(status().isNotFound());
        bruno.delete(url).andExpect(status().isNotFound());
        bruno.post("/api/v1/cards/" + cardId + "/recurring", """
                {"description": "X", "amount": 10, "startDate": "2026-03-03"}""")
                .andExpect(status().isNotFound());

        // excluída, libera o cartão e a pessoa
        ana.delete(url).andExpect(status().isNoContent());
        ana.delete("/api/v1/people/" + irmaId).andExpect(status().isNoContent());
        ana.delete("/api/v1/cards/" + cardId).andExpect(status().isNoContent());
    }
}
