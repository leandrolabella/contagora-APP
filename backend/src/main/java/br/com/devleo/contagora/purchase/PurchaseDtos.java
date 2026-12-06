package br.com.devleo.contagora.purchase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PurchaseDtos {

    private PurchaseDtos() {}

    /**
     * @param personId         quem fez a compra; vazio = o próprio dono do cartão
     * @param installmentCount número de parcelas; vazio = à vista (1)
     */
    public record CreatePurchaseRequest(
            Long personId,
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal totalAmount,
            @Min(1) @Max(72) Integer installmentCount,
            @NotNull LocalDate purchaseDate) {}

    /**
     * Edição completa da compra. As parcelas são recalculadas a partir dos novos dados.
     *
     * @param cardId           cartão da compra (pode mudar de cartão)
     * @param personId         quem fez a compra; vazio = o próprio dono do cartão
     * @param installmentCount número de parcelas; vazio = à vista (1)
     */
    public record UpdatePurchaseRequest(
            @NotNull Long cardId,
            Long personId,
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal totalAmount,
            @Min(1) @Max(72) Integer installmentCount,
            @NotNull LocalDate purchaseDate) {}

    public record PersonSummary(Long id, String name) {}

    /** Dados do comprovante anexado (o arquivo em si sai em GET /purchases/{id}/receipt). */
    public record ReceiptInfo(Long purchaseId, String fileName, String contentType, int sizeBytes) {}

    public record InstallmentResponse(int number, BigDecimal amount, String statementMonth) {

        static InstallmentResponse from(Installment i) {
            return new InstallmentResponse(i.getNumber(), i.getAmount(), i.getStatementYearMonth().toString());
        }
    }

    public record PurchaseResponse(
            Long id,
            Long cardId,
            PersonSummary person,
            String description,
            BigDecimal totalAmount,
            int installmentCount,
            LocalDate purchaseDate,
            List<InstallmentResponse> installments,
            ReceiptInfo receipt) {

        /** @param receipt comprovante da compra, ou null se não tiver */
        static PurchaseResponse from(Purchase p, ReceiptInfo receipt) {
            return new PurchaseResponse(
                    p.getId(),
                    p.getCard().getId(),
                    new PersonSummary(p.getPerson().getId(), p.getPerson().getName()),
                    p.getDescription(),
                    p.getTotalAmount(),
                    p.getInstallmentCount(),
                    p.getPurchaseDate(),
                    p.getInstallments().stream().map(InstallmentResponse::from).toList(),
                    receipt);
        }
    }
}
