package br.com.devleo.partecerta.recurring;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Valor de uma cobrança recorrente a partir de uma fatura (até a próxima mudança de valor). */
@Entity
@Table(name = "recurring_charge_price")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecurringPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recurring_charge_id")
    private RecurringCharge charge;

    /** Sempre o dia 1; use {@link #getFromYearMonth()}. */
    private LocalDate fromMonth;

    private BigDecimal amount;

    RecurringPrice(RecurringCharge charge, YearMonth fromMonth, BigDecimal amount) {
        this.charge = charge;
        this.fromMonth = fromMonth.atDay(1);
        this.amount = amount;
    }

    public YearMonth getFromYearMonth() {
        return YearMonth.from(fromMonth);
    }

    void moveTo(YearMonth month) {
        this.fromMonth = month.atDay(1);
    }

    void changeAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
