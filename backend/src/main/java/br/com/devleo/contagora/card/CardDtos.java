package br.com.devleo.contagora.card;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CardDtos {

    private CardDtos() {}

    public record CardRequest(
            @NotBlank @Size(max = 60) String nickname,
            @NotNull CardBrand brand,
            @NotNull @Min(1) @Max(31) Integer closingDay,
            @NotNull @Min(1) @Max(31) Integer dueDay) {}

    public record CardResponse(Long id, String nickname, CardBrand brand, int closingDay, int dueDay) {

        public static CardResponse from(Card card) {
            return new CardResponse(card.getId(), card.getNickname(), card.getBrand(), card.getClosingDay(), card.getDueDay());
        }
    }
}
