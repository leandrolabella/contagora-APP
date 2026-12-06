package br.com.devleo.partecerta.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

class BillingCycleTest {

    @Test
    void compraAntesDoFechamentoCaiNaFaturaDoMesQuandoVenceDepoisDoFechamento() {
        // fecha dia 5, vence dia 15
        assertThat(BillingCycle.statementMonthFor(LocalDate.of(2026, 3, 4), 5, 15)).isEqualTo(YearMonth.of(2026, 3));
    }

    @Test
    void compraNoDiaDoFechamentoVaiParaAProximaFatura() {
        assertThat(BillingCycle.statementMonthFor(LocalDate.of(2026, 3, 5), 5, 15)).isEqualTo(YearMonth.of(2026, 4));
    }

    @Test
    void vencimentoAntesDoFechamentoEhNoMesSeguinte() {
        // fecha dia 28, vence dia 8: compra de 10/03 fecha em 28/03 e vence em 08/04
        assertThat(BillingCycle.statementMonthFor(LocalDate.of(2026, 3, 10), 28, 8)).isEqualTo(YearMonth.of(2026, 4));
        // compra de 29/03 fecha em 28/04 e vence em 08/05
        assertThat(BillingCycle.statementMonthFor(LocalDate.of(2026, 3, 29), 28, 8)).isEqualTo(YearMonth.of(2026, 5));
    }

    @Test
    void diaInexistenteViraUltimoDiaDoMes() {
        // fecha dia 31: em fevereiro/2026 fecha no dia 28; compra do dia 28 já vai para a próxima
        assertThat(BillingCycle.statementMonthFor(LocalDate.of(2026, 2, 27), 31, 10)).isEqualTo(YearMonth.of(2026, 3));
        assertThat(BillingCycle.statementMonthFor(LocalDate.of(2026, 2, 28), 31, 10)).isEqualTo(YearMonth.of(2026, 4));
        assertThat(BillingCycle.closingDate(YearMonth.of(2026, 3), 31, 10)).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void datasDeFechamentoEVencimentoDaFatura() {
        assertThat(BillingCycle.closingDate(YearMonth.of(2026, 4), 28, 8)).isEqualTo(LocalDate.of(2026, 3, 28));
        assertThat(BillingCycle.dueDate(YearMonth.of(2026, 4), 8)).isEqualTo(LocalDate.of(2026, 4, 8));
        assertThat(BillingCycle.closingDate(YearMonth.of(2026, 4), 5, 15)).isEqualTo(LocalDate.of(2026, 4, 5));
    }
}
