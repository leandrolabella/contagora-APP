package br.com.devleo.contagora.statement;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.devleo.contagora.security.AuthenticatedUser;
import br.com.devleo.contagora.common.error.ApiException;
import br.com.devleo.contagora.statement.StatementDtos.StatementResponse;

/** {@code month} no formato AAAA-MM e se refere ao mês de VENCIMENTO da fatura. */
@RestController
@RequestMapping("/api/v1")
public class StatementController {

    private final StatementService statementService;

    public StatementController(StatementService statementService) {
        this.statementService = statementService;
    }

    @GetMapping("/statements/{month}")
    public StatementResponse ofUser(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable String month) {
        return statementService.ofUser(me.id(), parse(month));
    }

    @GetMapping("/cards/{cardId}/statements/{month}")
    public StatementResponse ofCard(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long cardId, @PathVariable String month) {
        return statementService.ofCard(me.id(), cardId, parse(month));
    }

    private static YearMonth parse(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MONTH", "Mês inválido. Use o formato AAAA-MM.");
        }
    }
}
