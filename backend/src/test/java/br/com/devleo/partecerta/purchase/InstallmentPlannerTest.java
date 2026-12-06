package br.com.devleo.partecerta.purchase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.devleo.partecerta.purchase.InstallmentPlanner.PlannedInstallment;

class InstallmentPlannerTest {

    @Test
    void centavosQueSobramVaoParaAPrimeiraParcela() {
        List<PlannedInstallment> plan = InstallmentPlanner.plan(new BigDecimal("100.00"), 3, YearMonth.of(2026, 11));

        assertThat(plan).extracting(PlannedInstallment::amount)
                .containsExactly(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
        assertThat(plan).extracting(PlannedInstallment::statementMonth)
                .containsExactly(YearMonth.of(2026, 11), YearMonth.of(2026, 12), YearMonth.of(2027, 1));
        assertThat(plan).extracting(PlannedInstallment::number).containsExactly(1, 2, 3);
    }

    @Test
    void somaDasParcelasEhSempreOTotal() {
        BigDecimal total = new BigDecimal("1234.57");
        BigDecimal sum = InstallmentPlanner.plan(total, 7, YearMonth.of(2026, 1)).stream()
                .map(PlannedInstallment::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(total);
    }

    @Test
    void aVistaGeraUmaParcela() {
        assertThat(InstallmentPlanner.plan(new BigDecimal("59.90"), 1, YearMonth.of(2026, 5)))
                .containsExactly(new PlannedInstallment(1, new BigDecimal("59.90"), YearMonth.of(2026, 5)));
    }

    @Test
    void recusaParcelaMenorQueUmCentavo() {
        assertThatThrownBy(() -> InstallmentPlanner.plan(new BigDecimal("0.05"), 10, YearMonth.of(2026, 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
