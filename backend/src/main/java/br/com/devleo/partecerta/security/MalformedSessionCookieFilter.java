package br.com.devleo.partecerta.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.session.web.http.SessionRepositoryFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Descarta cookies SESSION com formato inválido antes de chegarem ao Spring Session.
 * O cookie é um UUID em Base64; um valor adulterado pode decodificar para bytes que o Postgres recusa
 * na consulta, e a requisição viraria erro 500 em vez de um simples "não autenticado".
 */
@Component
@Order(SessionRepositoryFilter.DEFAULT_ORDER - 1)
public class MalformedSessionCookieFilter extends OncePerRequestFilter {

    private static final Pattern UUID_FORMAT =
            Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final String cookieName;

    public MalformedSessionCookieFilter(@Value("${server.servlet.session.cookie.name:SESSION}") String cookieName) {
        this.cookieName = cookieName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Cookie[] cookies = request.getCookies();
        if (cookies == null || Arrays.stream(cookies).allMatch(this::acceptable)) {
            chain.doFilter(request, response);
            return;
        }
        Cookie[] kept = Arrays.stream(cookies).filter(this::acceptable).toArray(Cookie[]::new);
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public Cookie[] getCookies() {
                return kept.length == 0 ? null : kept.clone();
            }
        }, response);
    }

    private boolean acceptable(Cookie cookie) {
        return !cookieName.equals(cookie.getName()) || isValidSessionId(cookie.getValue());
    }

    static boolean isValidSessionId(String cookieValue) {
        try {
            String id = new String(Base64.getDecoder().decode(cookieValue), StandardCharsets.UTF_8);
            return UUID_FORMAT.matcher(id).matches();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
