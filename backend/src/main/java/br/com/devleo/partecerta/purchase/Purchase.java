package br.com.devleo.partecerta.purchase;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.hibernate.annotations.BatchSize;

import br.com.devleo.partecerta.card.Card;
import br.com.devleo.partecerta.person.Person;
import br.com.devleo.partecerta.purchase.InstallmentPlanner.PlannedInstallment;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Compra feita num cartão do usuário por uma ou mais pessoas (ele mesmo e/ou quem pegou o cartão emprestado).
 * Com mais de uma pessoa, cada parcela é dividida em partes iguais entre elas (ver {@link Shares}).
 */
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

    // carregadas em lote (não junto com as parcelas: dois "join fetch" de coleção duplicariam as parcelas)
    @BatchSize(size = 100)
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "purchase_person",
            joinColumns = @JoinColumn(name = "purchase_id"),
            inverseJoinColumns = @JoinColumn(name = "person_id"))
    private Set<Person> people = new HashSet<>();

    private String description;

    private BigDecimal totalAmount;

    private int installmentCount;

    private LocalDate purchaseDate;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number")
    private List<Installment> installments = new ArrayList<>();

    public Purchase(Card card, Collection<Person> people, String description, BigDecimal totalAmount, LocalDate purchaseDate,
            List<PlannedInstallment> plan) {
        this.card = card;
        this.people.addAll(people);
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
    public void update(Card card, Collection<Person> people, String description, BigDecimal totalAmount, LocalDate purchaseDate,
            List<PlannedInstallment> plan) {
        this.card = card;
        this.people.retainAll(people);
        this.people.addAll(people);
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

    /** Quem fez a compra, na ordem de {@link Shares#ORDER} (dono do cartão primeiro, depois por nome). */
    public List<Person> getSharedBy() {
        return people.stream().sorted(Shares.ORDER).toList();
    }

    /** Parte de cada pessoa no valor total, na mesma ordem de {@link #getSharedBy()}. */
    public List<BigDecimal> totalShares() {
        int n = people.size();
        List<BigDecimal> totals = new ArrayList<>(java.util.Collections.nCopies(n, BigDecimal.ZERO));
        for (Installment i : installments) {
            List<BigDecimal> split = Shares.ofInstallment(this, i, n);
            for (int k = 0; k < n; k++) {
                totals.set(k, totals.get(k).add(split.get(k)));
            }
        }
        return totals;
    }
}
