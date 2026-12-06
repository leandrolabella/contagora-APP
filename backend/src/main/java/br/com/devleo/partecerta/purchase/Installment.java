package br.com.devleo.partecerta.purchase;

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

/** Uma parcela de uma compra, já atribuída à fatura (mês de vencimento) em que é cobrada. */
@Entity
@Table(name = "installment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Installment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id")
    private Purchase purchase;

    private int number;

    private BigDecimal amount;

    /** Sempre o dia 1 do mês da fatura; use {@link #getStatementYearMonth()}. */
    private LocalDate statementMonth;

    Installment(Purchase purchase, int number, BigDecimal amount, YearMonth statementMonth) {
        this.purchase = purchase;
        this.number = number;
        this.amount = amount;
        this.statementMonth = statementMonth.atDay(1);
    }

    void reschedule(BigDecimal amount, YearMonth statementMonth) {
        this.amount = amount;
        this.statementMonth = statementMonth.atDay(1);
    }

    public YearMonth getStatementYearMonth() {
        return YearMonth.from(statementMonth);
    }
}
