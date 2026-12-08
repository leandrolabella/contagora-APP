package br.com.devleo.partecerta.recurring;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.devleo.partecerta.recurring.RecurringDtos.CreateRecurringRequest;
import br.com.devleo.partecerta.recurring.RecurringDtos.EndRequest;
import br.com.devleo.partecerta.recurring.RecurringDtos.PriceRequest;
import br.com.devleo.partecerta.recurring.RecurringDtos.RecurringResponse;
import br.com.devleo.partecerta.recurring.RecurringDtos.UpdateRecurringRequest;
import br.com.devleo.partecerta.security.AuthenticatedUser;
import jakarta.validation.Valid;

/** Cobranças recorrentes (assinaturas e mensalidades). Os meses vêm no formato AAAA-MM (mês da fatura). */
@RestController
@RequestMapping("/api/v1")
public class RecurringController {

    private final RecurringService service;

    public RecurringController(RecurringService service) {
        this.service = service;
    }

    @PostMapping("/cards/{cardId}/recurring")
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringResponse create(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId,
            @Valid @RequestBody CreateRecurringRequest request) {
        return RecurringResponse.from(service.create(me.id(), cardId, request));
    }

    @GetMapping("/recurring")
    public List<RecurringResponse> list(@AuthenticationPrincipal AuthenticatedUser me) {
        return service.list(me.id()).stream().map(RecurringResponse::from).toList();
    }

    @GetMapping("/recurring/{id}")
    public RecurringResponse get(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id) {
        return RecurringResponse.from(service.get(me.id(), id));
    }

    @PutMapping("/recurring/{id}")
    public RecurringResponse update(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id,
            @Valid @RequestBody UpdateRecurringRequest request) {
        return RecurringResponse.from(service.update(me.id(), id, request));
    }

    @PostMapping("/recurring/{id}/prices")
    public RecurringResponse setPrice(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id,
            @Valid @RequestBody PriceRequest request) {
        return RecurringResponse.from(service.setPrice(me.id(), id, request));
    }

    @DeleteMapping("/recurring/{id}/prices/{priceId}")
    public RecurringResponse removePrice(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id,
            @PathVariable Long priceId) {
        return RecurringResponse.from(service.removePrice(me.id(), id, priceId));
    }

    @PutMapping("/recurring/{id}/end")
    public RecurringResponse end(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id,
            @Valid @RequestBody EndRequest request) {
        return RecurringResponse.from(service.end(me.id(), id, request));
    }

    @DeleteMapping("/recurring/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id) {
        service.delete(me.id(), id);
    }
}
