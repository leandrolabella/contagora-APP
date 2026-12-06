package br.com.devleo.contagora.purchase;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import br.com.devleo.contagora.card.Card;
import br.com.devleo.contagora.person.Person;
import br.com.devleo.contagora.purchase.InstallmentPlanner.PlannedInstallment;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Compra feita num cartão do usuário por uma pessoa (ele mesmo ou alguém a quem emprestou). */
@Entity
@Table(name = "purchase")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Purchase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id")
    private Card card;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id")
    private Person person;

    private String description;

    private BigDecimal totalAmount;

    private int installmentCount;

    private LocalDate purchaseDate;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number")
    private List<Installment> installments = new ArrayList<>();

    public Purchase(Card card, Person person, String description, BigDecimal totalAmount, LocalDate purchaseDate,
            List<PlannedInstallment> plan) {
        this.card = card;
        this.person = person;
        this.description = description;
        this.totalAmount = totalAmount;
        this.purchaseDate = purchaseDate;
        this.installmentCount = plan.size();
        plan.forEach(p -> installments.add(new Installment(this, p.number(), p.amount(), p.statementMonth())));
    }

    /**
     * Substitui os dados da compra e refaz as parcelas. As parcelas que continuam existindo (mesmo número) são
     * atualizadas no lugar, e só as que sobram ou faltam são removidas ou criadas: assim o Hibernate nunca precisa
     * inserir uma parcela com um número que ainda está ocupado (há um índice único em purchase_id + number).
     */
    public void update(Card card, Person person, String description, BigDecimal totalAmount, LocalDate purchaseDate,
            List<PlannedInstallment> plan) {
        this.card = card;
        this.person = person;
        this.description = description;
        this.totalAmount = totalAmount;
        this.purchaseDate = purchaseDate;
        this.installmentCount = plan.size();

        installments.removeIf(i -> i.getNumber() > plan.size());
        for (PlannedInstallment p : plan) {
            if (p.number() <= installments.size()) {
                installments.get(p.number() - 1).reschedule(p.amount(), p.statementMonth());
            } else {
                installments.add(new Installment(this, p.number(), p.amount(), p.statementMonth()));
            }
        }
    }
}
