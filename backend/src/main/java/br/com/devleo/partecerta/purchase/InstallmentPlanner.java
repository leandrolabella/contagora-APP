package br.com.devleo.partecerta.purchase;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Divide o valor total em parcelas mensais consecutivas.
 * Os centavos que não dividem por igual vão para a primeira parcela (ex.: R$ 100,00 em 3x = 33,34 + 33,33 + 33,33),
 * que é o que a maioria dos bancos faz.
 */
public final class InstallmentPlanner {

    private InstallmentPlanner() {}

    public record PlannedInstallment(int number, BigDecimal amount, YearMonth statementMonth) {}

    public static List<PlannedInstallment> plan(BigDecimal total, int count, YearMonth firstStatementMonth) {
        if (count < 1) {
            throw new IllegalArgumentException("count deve ser >= 1");
        }
        long totalCents = total.movePointRight(2).longValueExact();
        long base = totalCents / count;
        long remainder = totalCents % count;
        if (base < 1) {
            throw new IllegalArgumentException("cada parcela precisa de pelo menos 1 centavo");
        }
        List<PlannedInstallment> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long cents = i == 0 ? base + remainder : base;
            result.add(new PlannedInstallment(i + 1, BigDecimal.valueOf(cents, 2), firstStatementMonth.plusMonths(i)));
        }
        return result;
    }
}
