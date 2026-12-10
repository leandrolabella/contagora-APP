package br.com.devleo.partecerta.security;

import java.io.IOException;
import java.time.Instant;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Encerra o login que passou do prazo total ({@link LoginSession#MAX_AGE}), antes de o Spring Security lê-lo. */
class LoginMaxAgeFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // arquivos do frontend não usam a sessão: não vale buscá-la no banco
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null && LoginSession.isExpired(session, Instant.now())) {
            session.invalidate();
        }
        chain.doFilter(request, response);
    }
}
