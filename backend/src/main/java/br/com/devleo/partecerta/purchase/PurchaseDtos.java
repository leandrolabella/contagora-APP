package br.com.devleo.partecerta.purchase;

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

    /** Mais pessoas do que isso numa compra só é engano, não divisão. */
    public static final int MAX_PEOPLE = 20;

    /**
     * @param personIds        quem fez a compra; com mais de uma pessoa, o valor é dividido em partes iguais.
     *                         Vazio = o próprio dono do cartão
     * @param personId         forma antiga, com uma pessoa só; vale quando {@code personIds} vem vazio
     * @param installmentCount número de parcelas; vazio = à vista (1)
     */
    public record CreatePurchaseRequest(
            @Size(max = MAX_PEOPLE) List<@NotNull Long> personIds,
            Long personId,
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal totalAmount,
            @Min(1) @Max(72) Integer installmentCount,
            @NotNull LocalDate purchaseDate) {}

    /**
     * Edição completa da compra. As parcelas são recalculadas a partir dos novos dados.
     *
     * @param cardId           cartão da compra (pode mudar de cartão)
     * @param personIds        quem fez a compra (ver {@link CreatePurchaseRequest})
     * @param personId         forma antiga, com uma pessoa só
     * @param installmentCount número de parcelas; vazio = à vista (1)
     */
    public record UpdatePurchaseRequest(
            @NotNull Long cardId,
            @Size(max = MAX_PEOPLE) List<@NotNull Long> personIds,
            Long personId,
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal totalAmount,
            @Min(1) @Max(72) Integer installmentCount,
            @NotNull LocalDate purchaseDate) {}

    /** Uma das pessoas da compra e quanto do total fica com ela. */
    public record PersonShare(Long id, String name, boolean owner, BigDecimal amount) {}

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
            List<PersonShare> people,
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
                    people(p),
                    p.getDescription(),
                    p.getTotalAmount(),
                    p.getInstallmentCount(),
                    p.getPurchaseDate(),
                    p.getInstallments().stream().map(InstallmentResponse::from).toList(),
                    receipt);
        }

        private static List<PersonShare> people(Purchase p) {
            var people = p.getSharedBy();
            var shares = p.totalShares();
            return java.util.stream.IntStream.range(0, people.size())
                    .mapToObj(k -> new PersonShare(people.get(k).getId(), people.get(k).getName(),
                            people.get(k).isOwner(), shares.get(k)))
                    .toList();
        }
    }
}
