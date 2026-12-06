package br.com.devleo.contagora.purchase;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.devleo.contagora.card.BillingCycle;
import br.com.devleo.contagora.card.Card;
import br.com.devleo.contagora.card.CardService;
import br.com.devleo.contagora.common.error.ApiException;
import br.com.devleo.contagora.person.Person;
import br.com.devleo.contagora.person.PersonService;
import br.com.devleo.contagora.purchase.PurchaseDtos.CreatePurchaseRequest;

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
        Person person = request.personId() == null
                ? personService.getOwner(userId)
                : personService.get(userId, request.personId());
        int count = request.installmentCount() == null ? 1 : request.installmentCount();
        BigDecimal total = request.totalAmount();
        if (total.movePointRight(2).longValue() < count) {
            throw ApiException.unprocessable("AMOUNT_TOO_SMALL",
                    "O valor é pequeno demais para " + count + " parcelas (mínimo de R$ 0,01 por parcela).");
        }

        YearMonth firstStatement = BillingCycle.statementMonthFor(
                request.purchaseDate(), card.getClosingDay(), card.getDueDay());
        var plan = InstallmentPlanner.plan(total, count, firstStatement);

        return purchases.save(new Purchase(card, person, request.description().trim(), total,
                request.purchaseDate(), plan));
    }

    @Transactional(readOnly = true)
    public List<Purchase> listByCard(Long userId, Long cardId) {
        cardService.get(userId, cardId);
        return purchases.findAllByCardIdWithDetails(cardId);
    }

    @Transactional(readOnly = true)
    public Purchase get(Long userId, Long purchaseId) {
        return purchases.findByIdAndUserIdWithDetails(purchaseId, userId)
                .orElseThrow(() -> ApiException.notFound("PURCHASE_NOT_FOUND", "Compra não encontrada."));
    }

    /** Remove a compra e todas as parcelas dela. */
    @Transactional
    public void delete(Long userId, Long purchaseId) {
        purchases.delete(get(userId, purchaseId));
    }
}
