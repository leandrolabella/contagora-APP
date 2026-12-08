package br.com.devleo.partecerta.recurring;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import br.com.devleo.partecerta.purchase.PurchaseDtos;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class RecurringDtos {

    private RecurringDtos() {}

    /** Mês de fatura no formato AAAA-MM. */
    static final String MONTH = "\\d{4}-(0[1-9]|1[0-2])";

    /** Teto do prazo: 50 anos de cobranças mensais. */
    static final int MAX_CHARGES = 600;

    /**
     * @param personIds   quem divide a cobrança; vazio = o próprio dono do cartão
     * @param amount      valor mensal
     * @param startDate   dia da primeira cobrança; as próximas caem no mesmo dia dos meses seguintes
     * @param chargeCount quantas cobranças ao todo; vazio = sem prazo (até encerrar)
     */
    public record CreateRecurringRequest(
            @Size(max = PurchaseDtos.MAX_PEOPLE) List<@NotNull Long> personIds,
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotNull LocalDate startDate,
            @Min(1) @Max(MAX_CHARGES) Integer chargeCount) {}

    /** Edição dos dados da cobrança. O valor muda por {@link PriceRequest}, a partir de uma fatura. */
    public record UpdateRecurringRequest(
            @NotNull Long cardId,
            @Size(max = PurchaseDtos.MAX_PEOPLE) List<@NotNull Long> personIds,
            @NotBlank @Size(max = 200) String description,
            @NotNull LocalDate startDate,
            @Min(1) @Max(MAX_CHARGES) Integer chargeCount) {}

    /** Novo valor a partir da fatura {@code fromMonth} (AAAA-MM). As faturas anteriores ficam como estavam. */
    public record PriceRequest(
            @NotNull @Pattern(regexp = MONTH) String fromMonth,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount) {}

    /** Encerra a cobrança: {@code lastMonth} (AAAA-MM) é a última fatura cobrada. Vazio = reativa. */
    public record EndRequest(@Pattern(regexp = MONTH) String lastMonth) {}

    public record PersonRef(Long id, String name, boolean owner) {}

    public record PriceResponse(Long id, String fromMonth, BigDecimal amount) {}

    /**
     * @param firstMonth fatura da primeira cobrança (AAAA-MM)
     * @param endMonth   fatura em que foi encerrada, ou null
     * @param lastMonth  última fatura com cobrança (pelo prazo ou pelo encerramento), ou null se não tem fim
     * @param prices     histórico de valores, do mais antigo para o mais novo
     */
    public record RecurringResponse(
            Long id,
            Long cardId,
            String cardNickname,
            List<PersonRef> people,
            String description,
            LocalDate startDate,
            Integer chargeCount,
            String firstMonth,
            String endMonth,
            String lastMonth,
            List<PriceResponse> prices) {

        static RecurringResponse from(RecurringCharge r) {
            return new RecurringResponse(
                    r.getId(),
                    r.getCard().getId(),
                    r.getCard().getNickname(),
                    r.getSharedBy().stream().map(p -> new PersonRef(p.getId(), p.getName(), p.isOwner())).toList(),
                    r.getDescription(),
                    r.getStartDate(),
                    r.getChargeCount(),
                    r.getFirstYearMonth().toString(),
                    str(r.getEndYearMonth()),
                    str(r.getLastYearMonth()),
                    r.sortedPrices().stream()
                            .map(p -> new PriceResponse(p.getId(), p.getFromYearMonth().toString(), p.getAmount()))
                            .toList());
        }

        private static String str(YearMonth month) {
            return month == null ? null : month.toString();
        }
    }
}
