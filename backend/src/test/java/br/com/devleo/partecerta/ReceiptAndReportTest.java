package br.com.devleo.partecerta;

import static br.com.devleo.partecerta.ApiClient.id;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Comprovante anexado à compra e PDF do acerto do mês. */
@IntegrationTest
class ReceiptAndReportTest {

    /** Cabeçalho de um PNG válido o bastante para a detecção pelo conteúdo. */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H'};
    private static final byte[] PDF = "%PDF-1.7\n%fake\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    MockMvc mvc;

    @Test
    void anexaTrocaAbreERemoveOComprovante() throws Exception {
        ApiClient eva = ApiClient.register(mvc, "Eva");
        ApiClient outro = ApiClient.register(mvc, "Outro");
        long cardId = id(eva.post("/api/v1/cards",
                "{\"nickname\":\"Nubank\",\"brand\":\"MASTERCARD\",\"closingDay\":28,\"dueDay\":8}"));
        long purchaseId = id(eva.post("/api/v1/cards/" + cardId + "/purchases", """
                {"description": "Mercado", "totalAmount": 120.00, "purchaseDate": "2026-03-10"}"""));
        String receipt = "/api/v1/purchases/" + purchaseId + "/receipt";

        eva.get("/api/v1/purchases/" + purchaseId).andExpect(jsonPath("$.receipt").doesNotExist());
        eva.get(receipt).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RECEIPT_NOT_FOUND"));

        // o nome vem limpo (sem pasta) e com a extensão do tipo real, não a que veio no nome
        eva.upload(receipt, "../../nota fiscal.jpeg", "image/jpeg", PNG)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("nota fiscal.png"))
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.sizeBytes").value(PNG.length));
        eva.get("/api/v1/purchases/" + purchaseId).andExpect(jsonPath("$.receipt.fileName").value("nota fiscal.png"));
        eva.get("/api/v1/cards/" + cardId + "/purchases").andExpect(jsonPath("$[0].receipt.contentType").value("image/png"));
        eva.get("/api/v1/statements/2026-04").andExpect(jsonPath("$.items[0].hasReceipt").value(true));

        eva.get(receipt)
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG))
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // trocar por um PDF
        eva.upload(receipt, "recibo.pdf", "application/pdf", PDF)
                .andExpect(jsonPath("$.contentType").value("application/pdf"));
        eva.get(receipt).andExpect(content().bytes(PDF));

        // arquivo que não é foto nem PDF, mesmo com nome de foto, é recusado
        eva.upload(receipt, "foto.jpg", "image/jpeg", "<html><script>alert(1)</script>".getBytes())
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE"));
        eva.upload(receipt, "vazio.png", "image/png", new byte[0])
                .andExpect(jsonPath("$.code").value("EMPTY_FILE"));
        eva.upload(receipt, "grande.png", "image/png", big())
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));

        // de outro usuário: nem vê, nem troca, nem apaga
        outro.get(receipt).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PURCHASE_NOT_FOUND"));
        outro.upload(receipt, "x.png", "image/png", PNG).andExpect(status().isNotFound());
        outro.delete(receipt).andExpect(status().isNotFound());

        eva.delete(receipt).andExpect(status().isNoContent());
        eva.get(receipt).andExpect(status().isNotFound());
        eva.get("/api/v1/statements/2026-04").andExpect(jsonPath("$.items[0].hasReceipt").value(false));

        // excluir a compra leva o comprovante junto
        eva.upload(receipt, "x.png", "image/png", PNG).andExpect(status().isOk());
        eva.delete("/api/v1/purchases/" + purchaseId).andExpect(status().isNoContent());
    }

    @Test
    void geraOPdfDoAcertoDoMes() throws Exception {
        ApiClient fabi = ApiClient.register(mvc, "Fabi");
        long irmaId = id(fabi.post("/api/v1/people", "{\"name\":\"Irmã\"}"));
        long cardId = id(fabi.post("/api/v1/cards",
                "{\"nickname\":\"Itaú Black\",\"brand\":\"VISA\",\"closingDay\":28,\"dueDay\":8}"));
        fabi.post("/api/v1/cards/" + cardId + "/purchases", """
                {"personId": %d, "description": "Geladeira", "totalAmount": 3000.00,
                 "installmentCount": 3, "purchaseDate": "2026-03-10"}""".formatted(irmaId));
        fabi.post("/api/v1/cards/" + cardId + "/purchases", """
                {"description": "Farmácia", "totalAmount": 80.50, "purchaseDate": "2026-03-12"}""");

        byte[] geral = fabi.get("/api/v1/statements/2026-04/report.pdf")
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("acerto-2026-04.pdf")))
                .andReturn().getResponse().getContentAsByteArray();
        String text = text(geral);
        assertThat(text).contains("Acerto de abril de 2026", "Todos os cartões", "Irmã", "Fabi (titular)",
                "Geladeira", "1/3", "Farmácia", "à vista", "Itaú Black");
        assertThat(text.replace('\u00a0', ' ').replaceAll("\\s+", " "))
                .contains("R$ 1.080,50", "R$ 1.000,00", "R$ 80,50");

        byte[] doCartao = fabi.get("/api/v1/statements/2026-04/report.pdf?cardId=" + cardId)
                .andExpect(header().string("Content-Disposition", containsString("acerto-2026-04-itau-black.pdf")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(text(doCartao)).contains("Cartão Itaú Black", "fecha em 28/03/2026", "vence em 08/04/2026");

        // mês sem compras também gera
        assertThat(text(fabi.get("/api/v1/statements/2026-09/report.pdf").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray())).contains("Nenhuma compra cai nesta fatura.");

        // cartão de outro usuário: 404
        ApiClient.register(mvc, "Gabi").get("/api/v1/statements/2026-04/report.pdf?cardId=" + cardId)
                .andExpect(status().isNotFound());
    }

    private static byte[] big() {
        byte[] data = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, data, 0, PNG.length);
        return data;
    }

    private static String text(byte[] pdf) throws Exception {
        try (PdfReader reader = new PdfReader(pdf)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder all = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                all.append(extractor.getTextFromPage(page)).append('\n');
            }
            return all.toString();
        }
    }
}
