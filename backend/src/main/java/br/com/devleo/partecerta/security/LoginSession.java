package br.com.devleo.partecerta.security;

import java.time.Duration;
import java.time.Instant;

import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Por quanto tempo um login vale. Há dois prazos: sem uso (renovado a cada acesso) e total, contado do login, que
 * nem o uso diário estende. O total garante que um cookie roubado não valha para sempre.
 */
public final class LoginSession {

    /** Sem uso, login comum. */
    public static final Duration IDLE = Duration.ofDays(30);
    /** Sem uso, com "lembrar de mim". */
    public static final Duration IDLE_REMEMBERED = Duration.ofDays(90);
    /** Total, desde o login. */
    public static final Duration MAX_AGE = Duration.ofDays(180);

    static final String STARTED_AT = LoginSession.class.getName() + ".STARTED_AT";
    private static final String REMEMBERED = LoginSession.class.getName() + ".REMEMBERED";

    private LoginSession() {}

    /**
     * Marca o início do login. Sempre grava os dois prazos: a sessão pode ser a de um login anterior neste
     * navegador, e o que vale é a escolha de agora.
     */
    public static void start(HttpServletRequest request, boolean remember) {
        HttpSession session = request.getSession(true);
        session.setAttribute(STARTED_AT, Instant.now().toEpochMilli());
        session.setAttribute(REMEMBERED, remember);
        session.setMaxInactiveInterval((int) (remember ? IDLE_REMEMBERED : IDLE).toSeconds());
        keepCookie(request, remember);
    }

    /** Troca o id da sessão atual: uma cópia antiga do cookie deixa de valer, e este aparelho continua conectado. */
    public static void rotateId(HttpServletRequest request) {
        HttpSession session = request.getSession();
        keepCookie(request, Boolean.TRUE.equals(session.getAttribute(REMEMBERED)));
        request.changeSessionId();
    }

    static boolean isExpired(HttpSession session, Instant now) {
        // sessões abertas antes desta regra não têm a marca: vale a criação
        long start = session.getAttribute(STARTED_AT) instanceof Long marked ? marked : session.getCreationTime();
        return now.isAfter(Instant.ofEpochMilli(start).plus(MAX_AGE));
    }

    /** Com este atributo, o Spring Session grava o cookie com validade; sem ele, o cookie some ao fechar o navegador. */
    private static void keepCookie(HttpServletRequest request, boolean remember) {
        if (remember) {
            request.setAttribute(SpringSessionRememberMeServices.REMEMBER_ME_LOGIN_ATTR, true);
        }
    }
}
