package br.com.devleo.partecerta.card;

import java.util.List;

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

import br.com.devleo.partecerta.card.CardDtos.CardRequest;
import br.com.devleo.partecerta.card.CardDtos.CardResponse;
import br.com.devleo.partecerta.security.AuthenticatedUser;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/cards")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping
    public List<CardResponse> list(@AuthenticationPrincipal AuthenticatedUser me) {
        return cardService.list(me.id()).stream().map(CardResponse::from).toList();
    }

    @GetMapping("/{cardId}")
    public CardResponse get(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId) {
        return CardResponse.from(cardService.get(me.id(), cardId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CardResponse create(@AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody CardRequest request) {
        return CardResponse.from(cardService.create(me.id(), request));
    }

    @PutMapping("/{cardId}")
    public CardResponse update(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId,
            @Valid @RequestBody CardRequest request) {
        return CardResponse.from(cardService.update(me.id(), cardId, request));
    }

    @DeleteMapping("/{cardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId) {
        cardService.delete(me.id(), cardId);
    }
}
