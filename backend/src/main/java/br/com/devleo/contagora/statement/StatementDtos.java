package br.com.devleo.contagora.statement;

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

    public record StatementItem(
            Long purchaseId,
            CardSummary card,
            Long personId,
            String personName,
            String description,
            LocalDate purchaseDate,
            int installmentNumber,
            int installmentCount,
            BigDecimal amount,
            boolean hasReceipt) {}
}
