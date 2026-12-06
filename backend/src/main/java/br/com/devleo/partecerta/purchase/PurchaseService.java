package br.com.devleo.partecerta.purchase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashSet;
import java.util.List;

import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.devleo.partecerta.card.BillingCycle;
import br.com.devleo.partecerta.card.Card;
import br.com.devleo.partecerta.card.CardService;
import br.com.devleo.partecerta.common.error.ApiException;
import br.com.devleo.partecerta.person.Person;
import br.com.devleo.partecerta.person.PersonService;
import br.com.devleo.partecerta.purchase.InstallmentPlanner.PlannedInstallment;
import br.com.devleo.partecerta.purchase.PurchaseDtos.CreatePurchaseRequest;
import br.com.devleo.partecerta.purchase.PurchaseDtos.UpdatePurchaseRequest;

@Service
public class PurchaseService {

    private final PurchaseRepository purchases;
    private final CardService cardService;
    private final PersonService personService;

    public PurchaseService(PurchaseRepository purchases, CardService cardService, PersonService personService) {
        this.purchases = purchases;
        this.cardService = cardService;
        this.personService = personService;
    }

    /** Registra a compra e já gera as parcelas, cada uma na fatura em que vai ser cobrada. */
    @Transactional
    public Purchase create(Long userId, Long cardId, CreatePurchaseRequest request) {
        Card card = cardService.get(userId, cardId);
        List<Person> people = resolvePeople(userId, request.personIds(), request.personId());
        var plan = plan(card, request.totalAmount(), request.installmentCount(), request.purchaseDate(), people.size());
        return purchases.save(new Purchase(card, people, request.description().trim(), request.totalAmount(),
                request.purchaseDate(), plan));
    }

    /** Edita a compra inteira (até o cartão) e recalcula em quais faturas cada parcela cai. */
    @Transactional
    public Purchase update(Long userId, Long purchaseId, UpdatePurchaseRequest request) {
        Purchase purchase = get(userId, purchaseId);
        Card card = cardService.get(userId, request.cardId());
        List<Person> people = resolvePeople(userId, request.personIds(), request.personId());
        var plan = plan(card, request.totalAmount(), request.installmentCount(), request.purchaseDate(), people.size());
        purchase.update(card, people, request.description().trim(), request.totalAmount(), request.purchaseDate(),
                plan);
        return purchase;
    }

    /** Pessoas da compra (sem repetição). Nenhuma informada = o próprio dono do cartão. */
    private List<Person> resolvePeople(Long userId, List<Long> personIds, Long personId) {
        var ids = new LinkedHashSet<Long>();
        if (personIds != null && !personIds.isEmpty()) {
            ids.addAll(personIds);
        } else if (personId != null) {
            ids.add(personId);
        }
        if (ids.isEmpty()) {
            return List.of(personService.getOwner(userId));
        }
        return ids.stream().map(id -> personService.get(userId, id)).toList();
    }

    private static List<PlannedInstallment> plan(Card card, BigDecimal total, Integer installmentCount,
            LocalDate purchaseDate, int people) {
        int count = installmentCount == null ? 1 : installmentCount;
        // cada pessoa precisa de pelo menos 1 centavo em cada parcela
        if (total.movePointRight(2).longValue() < (long) count * people) {
            throw ApiException.unprocessable("AMOUNT_TOO_SMALL", people == 1
                    ? "O valor é pequeno demais para " + count + " parcelas (mínimo de R$ 0,01 por parcela)."
                    : "O valor é pequeno demais para dividir entre " + people + " pessoas em " + count
                            + (count == 1 ? " parcela." : " parcelas."));
        }
        YearMonth firstStatement = BillingCycle.statementMonthFor(purchaseDate, card.getClosingDay(),
                card.getDueDay());
        return InstallmentPlanner.plan(total, count, firstStatement);
    }

    @Transactional(readOnly = true)
    public List<Purchase> listByCard(Long userId, Long cardId) {
        cardService.get(userId, cardId);
        List<Purchase> list = purchases.findAllByCardIdWithDetails(cardId);
        list.forEach(p -> Hibernate.initialize(p.getPeople()));
        return list;
    }

    @Transactional(readOnly = true)
    public Purchase get(Long userId, Long purchaseId) {
        Purchase purchase = purchases.findByIdAndUserIdWithDetails(purchaseId, userId)
                .orElseThrow(() -> ApiException.notFound("PURCHASE_NOT_FOUND", "Compra não encontrada."));
        Hibernate.initialize(purchase.getPeople());
        return purchase;
    }

    /** Remove a compra e todas as parcelas dela. */
    @Transactional
    public void delete(Long userId, Long purchaseId) {
        purchases.delete(get(userId, purchaseId));
    }
}
