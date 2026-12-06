package br.com.devleo.contagora.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.devleo.contagora.auth.AuthDtos.ChangePasswordRequest;
import br.com.devleo.contagora.auth.AuthDtos.CsrfResponse;
import br.com.devleo.contagora.auth.AuthDtos.LoginRequest;
import br.com.devleo.contagora.auth.AuthDtos.MeResponse;
import br.com.devleo.contagora.auth.AuthDtos.RegisterRequest;
import br.com.devleo.contagora.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * Cadastro, login e dados da conta. O logout não está aqui: é o LogoutFilter do Spring Security
 * em POST /api/v1/auth/logout (ver SecurityConfig).
 */
@RestController
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(AuthService authService, AuthenticationManager authenticationManager,
            SessionAuthenticationStrategy sessionStrategy, SecurityContextRepository securityContextRepository) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.sessionStrategy = sessionStrategy;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/api/v1/auth/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    /** Cria a conta e já entra nela. */
    @PostMapping("/api/v1/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public MeResponse register(@Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        authService.register(request);
        return login(new LoginRequest(request.email(), request.password()), httpRequest, httpResponse);
    }

    @PostMapping("/api/v1/auth/login")
    public MeResponse login(@Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication auth = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        // novo id de sessão + novo token CSRF, depois grava o SecurityContext na sessão (Postgres)
        sessionStrategy.onAuthentication(auth, httpRequest, httpResponse);
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(auth);
        contextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        // A estratégia acima trocou o token CSRF, mas ele só é gravado no cookie quando alguém o lê.
        // Lendo aqui, a resposta do login já leva o XSRF-TOKEN novo e a próxima escrita do frontend funciona.
        CsrfToken newToken = (CsrfToken) httpRequest.getAttribute(CsrfToken.class.getName());
        if (newToken != null) {
            newToken.getToken();
        }
        return MeResponse.from((AuthenticatedUser) auth.getPrincipal());
    }

    @GetMapping("/api/v1/me")
    public MeResponse me(@AuthenticationPrincipal AuthenticatedUser me) {
        return MeResponse.from(me);
    }

    @PutMapping("/api/v1/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthenticatedUser me,
            @Valid @RequestBody ChangePasswordRequest request, HttpServletRequest httpRequest) {
        authService.changePassword(me.id(), request.currentPassword(), request.newPassword(),
                httpRequest.getSession().getId());
    }
}
