package br.com.devleo.partecerta.card;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Regras de calendário da fatura. Uma fatura é identificada pelo mês de VENCIMENTO
 * ("fatura de março" = a que vence em março), como os bancos costumam chamar.
 *
 * <ul>
 *   <li>A fatura fecha no {@code closingDay}; compras feitas a partir desse dia caem na fatura seguinte.</li>
 *   <li>Se {@code dueDay > closingDay}, o vencimento é no mesmo mês do fechamento (fecha 05, vence 15);
 *       senão, no mês seguinte (fecha 28, vence 08).</li>
 *   <li>Dias que não existem no mês (31 em abril, 30 em fevereiro) viram o último dia do mês.</li>
 * </ul>
 */
public final class BillingCycle {

    private BillingCycle() {}

    /** Mês da fatura em que cai uma compra feita em {@code purchaseDate}. */
    public static YearMonth statementMonthFor(LocalDate purchaseDate, int closingDay, int dueDay) {
        YearMonth purchaseMonth = YearMonth.from(purchaseDate);
        LocalDate closingThisMonth = dayIn(purchaseMonth, closingDay);
        YearMonth closingMonth = purchaseDate.isBefore(closingThisMonth) ? purchaseMonth : purchaseMonth.plusMonths(1);
        return dueInSameMonth(closingDay, dueDay) ? closingMonth : closingMonth.plusMonths(1);
    }

    /** Data em que fecha a fatura que vence em {@code statementMonth}. */
    public static LocalDate closingDate(YearMonth statementMonth, int closingDay, int dueDay) {
        YearMonth closingMonth = dueInSameMonth(closingDay, dueDay) ? statementMonth : statementMonth.minusMonths(1);
        return dayIn(closingMonth, closingDay);
    }

    /** Data de vencimento da fatura de {@code statementMonth}. */
    public static LocalDate dueDate(YearMonth statementMonth, int dueDay) {
        return dayIn(statementMonth, dueDay);
    }

    private static boolean dueInSameMonth(int closingDay, int dueDay) {
        return dueDay > closingDay;
    }

    private static LocalDate dayIn(YearMonth month, int day) {
        return month.atDay(Math.min(day, month.lengthOfMonth()));
    }
}
