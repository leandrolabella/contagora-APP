package br.com.devleo.partecerta.purchase;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.devleo.partecerta.purchase.PurchaseDtos.CreatePurchaseRequest;
import br.com.devleo.partecerta.purchase.PurchaseDtos.PurchaseResponse;
import br.com.devleo.partecerta.purchase.PurchaseDtos.ReceiptInfo;
import br.com.devleo.partecerta.purchase.PurchaseDtos.UpdatePurchaseRequest;
import br.com.devleo.partecerta.security.AuthenticatedUser;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class PurchaseController {

    private final PurchaseService purchaseService;
    private final ReceiptService receiptService;

    public PurchaseController(PurchaseService purchaseService, ReceiptService receiptService) {
        this.purchaseService = purchaseService;
        this.receiptService = receiptService;
    }

    @PostMapping("/cards/{cardId}/purchases")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse create(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId,
            @Valid @RequestBody CreatePurchaseRequest request) {
        return PurchaseResponse.from(purchaseService.create(me.id(), cardId, request), null);
    }

    @GetMapping("/cards/{cardId}/purchases")
    public List<PurchaseResponse> listByCard(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId) {
        List<Purchase> list = purchaseService.listByCard(me.id(), cardId);
        Map<Long, ReceiptInfo> receipts = receiptService.infoOf(list.stream().map(Purchase::getId).toList());
        return list.stream().map(p -> PurchaseResponse.from(p, receipts.get(p.getId()))).toList();
    }

    @GetMapping("/purchases/{purchaseId}")
    public PurchaseResponse get(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long purchaseId) {
        return withReceipt(purchaseService.get(me.id(), purchaseId));
    }

    @PutMapping("/purchases/{purchaseId}")
    public PurchaseResponse update(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long purchaseId,
            @Valid @RequestBody UpdatePurchaseRequest request) {
        return withReceipt(purchaseService.update(me.id(), purchaseId, request));
    }

    @DeleteMapping("/purchases/{purchaseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long purchaseId) {
        purchaseService.delete(me.id(), purchaseId);
    }

    private PurchaseResponse withReceipt(Purchase purchase) {
        return PurchaseResponse.from(purchase, receiptService.infoOf(List.of(purchase.getId())).get(purchase.getId()));
    }
}
