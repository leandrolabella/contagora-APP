package br.com.devleo.partecerta.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class StatementDtos {

    private StatementDtos() {}

    /**
     * Fatura de um mês (mês de vencimento). Na visão de um cartão, {@code card}, {@code closingDate} e
     * {@code dueDate} vêm preenchidos; na visão geral do usuário (todos os cartões), vêm nulos.
     */
    public record StatementResponse(
            String month,
            CardSummary card,
            LocalDate closingDate,
            LocalDate dueDate,
            BigDecimal total,
            List<PersonTotal> people,
            List<StatementItem> items) {}

    public record CardSummary(Long id, String nickname) {}

    /** Quanto cada pessoa deve nesta fatura. */
    public record PersonTotal(Long personId, String name, boolean owner, BigDecimal total) {}

    /**
     * Uma parcela que cai na fatura. {@code amount} é o valor da parcela; {@code shares} diz quanto dela fica com
     * cada pessoa (uma só, ou várias quando a compra foi dividida).
     * <p>
     * Numa cobrança recorrente, {@code purchaseId} vem nulo e {@code recurringId} preenchido; {@code purchaseDate} é
     * o dia da cobrança, {@code installmentNumber} é qual cobrança é esta (1 = a primeira) e
     * {@code installmentCount} é o prazo, ou 0 quando não tem prazo.
     */
    public record StatementItem(
            Long purchaseId,
            Long recurringId,
            CardSummary card,
            String description,
            LocalDate purchaseDate,
            int installmentNumber,
            int installmentCount,
            BigDecimal amount,
            boolean hasReceipt,
            List<ItemShare> shares) {

        public boolean recurring() {
            return recurringId != null;
        }

        /** Parte desta pessoa na parcela, ou null se ela não participa da compra. */
        public ItemShare shareOf(Long personId) {
            return shares.stream().filter(s -> s.personId().equals(personId)).findFirst().orElse(null);
        }
    }

    public record ItemShare(Long personId, String name, boolean owner, BigDecimal amount) {}
}
