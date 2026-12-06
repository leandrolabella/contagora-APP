package br.com.devleo.partecerta.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import br.com.devleo.partecerta.common.error.Problems;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Erros nos filtros do Spring Security (antes do controller) não passam pelo GlobalExceptionHandler.
 * Estes handlers mantêm o mesmo formato ProblemDetail para 401 e 403, em vez do redirect/HTML padrão.
 */
@Component
class ProblemDetailSecurityHandlers {

    private final JsonMapper jsonMapper;

    ProblemDetailSecurityHandlers(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    AuthenticationEntryPoint entryPoint() {
        return (request, response, ex) -> write(response,
                Problems.of(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Faça login para continuar."));
    }

    /** Também cobre token CSRF ausente/inválido (que o Spring trata como acesso negado). */
    AccessDeniedHandler accessDeniedHandler() {
        return (request, response, ex) -> write(response,
                Problems.of(HttpStatus.FORBIDDEN, "FORBIDDEN", "Acesso negado. Recarregue a página e tente de novo."));
    }

    void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), problem);
    }
}
