package br.com.devleo.partecerta.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

import br.com.devleo.partecerta.common.error.Problems;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Limite de tentativas nas rotas que conferem senha ou código, criam conta ou mandam e-mail (padrão: 10 por
 * minuto por IP em cada rota). Dificulta adivinhar senhas e códigos por força bruta e usar o app para disparar
 * e-mails em massa.
 *
 * <p>O IP vem de request.getRemoteAddr(): com server.forward-headers-strategy=native, o Tomcat só usa o
 * X-Forwarded-For quando a conexão vem de um proxy da rede interna. A rota é comparada já decodificada,
 * como o Spring MVC faz, para que "/api/v1/auth/%6Cogin" não escape do contador.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> LIMITED_PATHS = Set.of(
            "/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/me/password",
            "/api/v1/auth/login/2fa", "/api/v1/auth/login/2fa/resend",
            "/api/v1/auth/password/forgot", "/api/v1/auth/password/reset",
            "/api/v1/me/2fa/setup", "/api/v1/me/2fa/enable", "/api/v1/me/2fa/disable");

    private static final UrlPathHelper PATHS = new UrlPathHelper();

    private final boolean enabled;
    private final FixedWindowRateLimiter limiter;
    private final ProblemDetailSecurityHandlers writer;

    public AuthRateLimitFilter(
            @Value("${partecerta.rate-limit.enabled:true}") boolean enabled,
            @Value("${partecerta.rate-limit.auth-per-minute:10}") int perMinute,
            ProblemDetailSecurityHandlers writer) {
        this.enabled = enabled;
        this.limiter = new FixedWindowRateLimiter(perMinute, Duration.ofMinutes(1), Clock.systemUTC());
        this.writer = writer;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || !"POST".equals(request.getMethod()) && !"PUT".equals(request.getMethod())
                || !LIMITED_PATHS.contains(PATHS.getLookupPathForRequest(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getRemoteAddr() + " " + PATHS.getLookupPathForRequest(request);
        if (limiter.tryAcquire(key)) {
            chain.doFilter(request, response);
            return;
        }
        response.setHeader("Retry-After", String.valueOf(limiter.secondsUntilReset()));
        writer.write(response, Problems.of(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                "Muitas tentativas em pouco tempo. Aguarde um minuto e tente de novo."));
    }
}
