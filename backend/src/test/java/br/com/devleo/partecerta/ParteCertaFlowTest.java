package br.com.devleo.partecerta;

import static br.com.devleo.partecerta.ApiClient.id;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Fluxo principal: usuário empresta o cartão, registra compras e consulta a fatura de cada mês. */
@IntegrationTest
class ParteCertaFlowTest {

    @Autowired
    MockMvc mvc;

    @Test
    void faturaMostraQuantoCadaPessoaDeve() throws Exception {
        ApiClient leandro = ApiClient.register(mvc, "Leandro");
        long maeId = id(leandro.post("/api/v1/people", "{\"name\":\"Mãe\"}").andExpect(status().isCreated()));

        // dono aparece primeiro, criado automaticamente com a conta
        leandro.get("/api/v1/people")
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Leandro"))
                .andExpect(jsonPath("$[0].owner").value(true));

        // fecha dia 28, vence dia 8
        long cardId = id(leandro.post("/api/v1/cards",
                "{\"nickname\":\"Nubank\",\"brand\":\"MASTERCARD\",\"closingDay\":28,\"dueDay\":8}")
                .andExpect(status().isCreated()));
        String purchases = "/api/v1/cards/" + cardId + "/purchases";

        // mãe: geladeira de R$ 3.000,00 em 3x, comprada em 10/03 -> faturas de abril, maio e junho
        leandro.post(purchases, """
                {"personId": %d, "description": "Geladeira", "totalAmount": 3000.00,
                 "installmentCount": 3, "purchaseDate": "2026-03-10"}""".formatted(maeId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.installments", hasSize(3)))
                .andExpect(jsonPath("$.installments[0].statementMonth").value("2026-04"))
                .andExpect(jsonPath("$.installments[2].statementMonth").value("2026-06"));

        // sem personId = o próprio dono; à vista
        leandro.post(purchases, """
                {"description": "Mercado", "totalAmount": 250.50, "purchaseDate": "2026-03-20"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.people[0].name").value("Leandro"))
                .andExpect(jsonPath("$.installmentCount").value(1));

        leandro.get("/api/v1/cards/" + cardId + "/statements/2026-04")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closingDate").value("2026-03-28"))
                .andExpect(jsonPath("$.dueDate").value("2026-04-08"))
                .andExpect(jsonPath("$.total").value(1250.50))
                .andExpect(jsonPath("$.people", hasSize(2)))
                .andExpect(jsonPath("$.people[0].name").value("Leandro"))
                .andExpect(jsonPath("$.people[0].total").value(250.50))
                .andExpect(jsonPath("$.people[1].name").value("Mãe"))
                .andExpect(jsonPath("$.people[1].total").value(1000.00))
                .andExpect(jsonPath("$.items", hasSize(2)));

        // maio: só a 2ª parcela da geladeira, na visão geral (todos os cartões)
        leandro.get("/api/v1/statements/2026-05")
                .andExpect(jsonPath("$.total").value(1000.00))
                .andExpect(jsonPath("$.items[0].installmentNumber").value(2))
                .andExpect(jsonPath("$.items[0].installmentCount").value(3));
    }

    @Test
    void naoDeixaRemoverPessoaComComprasNemMexerNosDadosDeOutroUsuario() throws Exception {
        ApiClient ana = ApiClient.register(mvc, "Ana");
        ApiClient bruno = ApiClient.register(mvc, "Bruno");
        long irmaoId = id(ana.post("/api/v1/people", "{\"name\":\"Irmão\"}"));
        long strangerId = id(bruno.post("/api/v1/people", "{\"name\":\"Fulano\"}"));
        long cardId = id(ana.post("/api/v1/cards",
                "{\"nickname\":\"Itaú\",\"brand\":\"VISA\",\"closingDay\":5,\"dueDay\":15}"));
        String purchases = "/api/v1/cards/" + cardId + "/purchases";

        long purchaseId = id(ana.post(purchases, """
                {"personId": %d, "description": "Tênis", "totalAmount": 400, "purchaseDate": "2026-06-01"}"""
                .formatted(irmaoId)).andExpect(status().isCreated()));

        ana.delete("/api/v1/people/" + irmaoId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERSON_HAS_PURCHASES"));

        // pessoa de outro usuário não pode ser usada
        ana.post(purchases, """
                {"personId": %d, "description": "X", "totalAmount": 10, "purchaseDate": "2026-06-01"}"""
                .formatted(strangerId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));

        // cartão e compra de outro usuário são invisíveis (404, não 403: nem revela que existem)
        bruno.get("/api/v1/cards/" + cardId).andExpect(status().isNotFound());
        bruno.get(purchases).andExpect(status().isNotFound());
        bruno.delete("/api/v1/purchases/" + purchaseId).andExpect(status().isNotFound());
        ana.get("/api/v1/purchases/" + purchaseId).andExpect(status().isOk());
    }

    @Test
    void editarCompraRecalculaAsParcelasEMoveEntreFaturas() throws Exception {
        ApiClient dani = ApiClient.register(mvc, "Dani");
        ApiClient intruso = ApiClient.register(mvc, "Intruso");
        long paiId = id(dani.post("/api/v1/people", "{\"name\":\"Pai\"}"));
        long nubank = id(dani.post("/api/v1/cards",
                "{\"nickname\":\"Nubank\",\"brand\":\"MASTERCARD\",\"closingDay\":28,\"dueDay\":8}"));
        long itau = id(dani.post("/api/v1/cards",
                "{\"nickname\":\"Itaú\",\"brand\":\"VISA\",\"closingDay\":5,\"dueDay\":15}"));

        // 3x no Nubank, comprada em 10/03 -> abril, maio, junho
        long purchaseId = id(dani.post("/api/v1/cards/" + nubank + "/purchases", """
                {"personId": %d, "description": "TV", "totalAmount": 3000.00,
                 "installmentCount": 3, "purchaseDate": "2026-03-10"}""".formatted(paiId)));
        String url = "/api/v1/purchases/" + purchaseId;

        // vira 2x no Itaú, da própria Dani, comprada em 06/03 (depois do fechamento do dia 5) -> abril e maio
        dani.put(url, """
                {"cardId": %d, "description": " TV 50\\" ", "totalAmount": 1000.01,
                 "installmentCount": 2, "purchaseDate": "2026-03-06"}""".formatted(itau))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardId").value(itau))
                .andExpect(jsonPath("$.people[0].name").value("Dani"))
                .andExpect(jsonPath("$.description").value("TV 50\""))
                .andExpect(jsonPath("$.installmentCount").value(2))
                .andExpect(jsonPath("$.installments", hasSize(2)))
                .andExpect(jsonPath("$.installments[0].amount").value(500.01))
                .andExpect(jsonPath("$.installments[0].statementMonth").value("2026-04"))
                .andExpect(jsonPath("$.installments[1].amount").value(500.00))
                .andExpect(jsonPath("$.installments[1].statementMonth").value("2026-05"));

        // saiu do Nubank e de junho
        dani.get("/api/v1/cards/" + nubank + "/statements/2026-04").andExpect(jsonPath("$.items", hasSize(0)));
        dani.get("/api/v1/statements/2026-06").andExpect(jsonPath("$.items", hasSize(0)));
        dani.get("/api/v1/cards/" + itau + "/statements/2026-05")
                .andExpect(jsonPath("$.total").value(500.00))
                .andExpect(jsonPath("$.items[0].installmentNumber").value(2))
                .andExpect(jsonPath("$.items[0].installmentCount").value(2));

        // aumentar as parcelas cria as que faltam, sem conflito de numeração
        dani.put(url, """
                {"cardId": %d, "personId": %d, "description": "TV", "totalAmount": 1000.00,
                 "installmentCount": 4, "purchaseDate": "2026-03-06"}""".formatted(itau, paiId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.people[0].name").value("Pai"))
                .andExpect(jsonPath("$.installments", hasSize(4)))
                .andExpect(jsonPath("$.installments[3].number").value(4))
                .andExpect(jsonPath("$.installments[3].statementMonth").value("2026-07"));
        dani.get(url).andExpect(jsonPath("$.installments", hasSize(4)));

        // validação e regras iguais às do cadastro
        dani.put(url, "{\"description\":\"\",\"totalAmount\":0,\"purchaseDate\":null}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(4)));
        dani.put(url, """
                {"cardId": %d, "description": "TV", "totalAmount": 0.02,
                 "installmentCount": 3, "purchaseDate": "2026-03-06"}""".formatted(itau))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AMOUNT_TOO_SMALL"));

        // outro usuário não edita a compra nem a move para um cartão que não é dele
        long cartaoDoIntruso = id(intruso.post("/api/v1/cards",
                "{\"nickname\":\"Meu\",\"brand\":\"ELO\",\"closingDay\":1,\"dueDay\":10}"));
        String body = """
                {"cardId": %d, "description": "Roubada", "totalAmount": 1, "purchaseDate": "2026-03-06"}""";
        intruso.put(url, body.formatted(cartaoDoIntruso))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PURCHASE_NOT_FOUND"));
        dani.put(url, body.formatted(cartaoDoIntruso))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));
        dani.get(url).andExpect(jsonPath("$.description").value("TV"));
    }

    @Test
    void validaDadosDaCompra() throws Exception {
        ApiClient carla = ApiClient.register(mvc, "Carla");
        long cardId = id(carla.post("/api/v1/cards",
                "{\"nickname\":\"Inter\",\"brand\":\"ELO\",\"closingDay\":10,\"dueDay\":20}"));
        String purchases = "/api/v1/cards/" + cardId + "/purchases";

        carla.post(purchases, "{\"description\":\"\",\"totalAmount\":-1,\"purchaseDate\":null}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(3)));

        carla.post(purchases, """
                {"description": "Chiclete", "totalAmount": 0.05, "installmentCount": 10, "purchaseDate": "2026-06-01"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AMOUNT_TOO_SMALL"));

        carla.get("/api/v1/statements/2026-13")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MONTH"));
    }
}
