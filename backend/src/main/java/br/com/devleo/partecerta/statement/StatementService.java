package br.com.devleo.partecerta.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.devleo.partecerta.card.BillingCycle;
import br.com.devleo.partecerta.card.Card;
import br.com.devleo.partecerta.card.CardService;
import br.com.devleo.partecerta.common.error.ApiException;
import br.com.devleo.partecerta.person.Person;
import br.com.devleo.partecerta.purchase.Installment;
import br.com.devleo.partecerta.purchase.InstallmentRepository;
import br.com.devleo.partecerta.purchase.Purchase;
import br.com.devleo.partecerta.purchase.ReceiptService;
import br.com.devleo.partecerta.purchase.Shares;
import br.com.devleo.partecerta.recurring.RecurringCharge;
import br.com.devleo.partecerta.recurring.RecurringService;
import br.com.devleo.partecerta.statement.StatementDtos.CardSummary;
import br.com.devleo.partecerta.statement.StatementDtos.ItemShare;
import br.com.devleo.partecerta.statement.StatementDtos.PersonTotal;
import br.com.devleo.partecerta.statement.StatementDtos.StatementItem;
import br.com.devleo.partecerta.statement.StatementDtos.StatementResponse;
import br.com.devleo.partecerta.user.UserRepository;

@Service
public class StatementService {

    private final InstallmentRepository installments;
    private final CardService cardService;
    private final UserRepository users;
    private final ReceiptService receiptService;
    private final RecurringService recurringService;

    public StatementService(InstallmentRepository installments, CardService cardService, UserRepository users,
            ReceiptService receiptService, RecurringService recurringService) {
        this.installments = installments;
        this.cardService = cardService;
        this.users = users;
        this.receiptService = receiptService;
        this.recurringService = recurringService;
    }

    /** Fatura de um cartão no mês: o que entrou nela e quanto cada pessoa deve. */
    @Transactional(readOnly = true)
    public StatementResponse ofCard(Long userId, Long cardId, YearMonth month) {
        Card card = cardService.get(userId, cardId);
        List<Installment> items = installments.findStatementOfCard(userId, cardId, month.atDay(1));
        return build(month, new CardSummary(card.getId(), card.getNickname()),
                BillingCycle.closingDate(month, card.getClosingDay(), card.getDueDay()),
                BillingCycle.dueDate(month, card.getDueDay()),
                items, recurringService.chargedInCard(userId, cardId, month));
    }

    /** Todas as faturas do usuário que vencem no mês, somadas: "este mês, quem me deve quanto". */
    @Transactional(readOnly = true)
    public StatementResponse ofUser(Long userId, YearMonth month) {
        if (!users.existsById(userId)) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuário não encontrado.");
        }
        return build(month, null, null, null, installments.findStatementOfUser(userId, month.atDay(1)),
                recurringService.chargedInUser(userId, month));
    }

    private StatementResponse build(YearMonth month, CardSummary card, LocalDate closingDate,
            LocalDate dueDate, List<Installment> items, List<RecurringCharge> recurring) {
        Set<Long> withReceipt = receiptService.infoOf(
                items.stream().map(i -> i.getPurchase().getId()).distinct().toList()).keySet();
        List<StatementItem> statementItems = new ArrayList<>(items.stream()
                .map(i -> toItem(i, withReceipt.contains(i.getPurchase().getId())))
                .toList());
        recurring.forEach(r -> statementItems.add(toItem(r, month)));
        // mesma ordem das parcelas: por cartão (na visão geral) e depois pela data
        Comparator<StatementItem> byDate = Comparator.comparing(StatementItem::purchaseDate);
        statementItems.sort(card != null ? byDate
                : Comparator.comparing((StatementItem i) -> i.card().nickname().toLowerCase()).thenComparing(byDate));

        Map<Long, PersonTotal> byPerson = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (StatementItem item : statementItems) {
            for (ItemShare share : item.shares()) {
                byPerson.merge(share.personId(), new PersonTotal(share.personId(), share.name(), share.owner(), share.amount()),
                        (a, b) -> new PersonTotal(a.personId(), a.name(), a.owner(), a.total().add(b.total())));
            }
            total = total.add(item.amount());
        }
        List<PersonTotal> people = byPerson.values().stream()
                .sorted(Comparator.comparing(PersonTotal::owner).reversed()
                        .thenComparing(pt -> pt.name().toLowerCase()))
                .toList();
        return new StatementResponse(month.toString(), card, closingDate, dueDate, total, people, statementItems);
    }

    private static StatementItem toItem(Installment i, boolean hasReceipt) {
        Purchase p = i.getPurchase();
        List<Person> people = p.getSharedBy();
        List<BigDecimal> split = Shares.ofInstallment(p, i, people.size());
        List<ItemShare> shares = new ArrayList<>(people.size());
        for (int k = 0; k < people.size(); k++) {
            Person person = people.get(k);
            shares.add(new ItemShare(person.getId(), person.getName(), person.isOwner(), split.get(k)));
        }
        return new StatementItem(
                p.getId(),
                null,
                new CardSummary(p.getCard().getId(), p.getCard().getNickname()),
                p.getDescription(),
                p.getPurchaseDate(),
                i.getNumber(),
                p.getInstallmentCount(),
                i.getAmount(),
                hasReceipt,
                shares);
    }

    private static StatementItem toItem(RecurringCharge r, YearMonth month) {
        List<Person> people = r.getSharedBy();
        List<BigDecimal> split = r.sharesIn(month);
        List<ItemShare> shares = new ArrayList<>(people.size());
        for (int k = 0; k < people.size(); k++) {
            Person person = people.get(k);
            shares.add(new ItemShare(person.getId(), person.getName(), person.isOwner(), split.get(k)));
        }
        int index = r.indexOf(month);
        return new StatementItem(
                null,
                r.getId(),
                new CardSummary(r.getCard().getId(), r.getCard().getNickname()),
                r.getDescription(),
                r.chargeDate(index),
                index + 1,
                r.getChargeCount() == null ? 0 : r.getChargeCount(),
                r.amountIn(month),
                false,
                shares);
    }
}
