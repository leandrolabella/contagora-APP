package br.com.devleo.partecerta.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.devleo.partecerta.auth.AuthDtos.RegisterRequest;
import br.com.devleo.partecerta.auth.OneTimeCode.Purpose;
import br.com.devleo.partecerta.common.error.ApiException;
import br.com.devleo.partecerta.mail.Mailer;
import br.com.devleo.partecerta.user.User;
import br.com.devleo.partecerta.user.UserService;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;
    private final OneTimeCodes codes;
    private final Mailer mailer;
    private final String appUrl;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder,
            FindByIndexNameSessionRepository<? extends Session> sessions, OneTimeCodes codes, Mailer mailer,
            @Value("${partecerta.app-url}") String appUrl) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.codes = codes;
        this.mailer = mailer;
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    @Transactional
    public User register(RegisterRequest request) {
        return userService.create(request.name(), request.email(), passwordEncoder.encode(request.password()));
    }

    /**
     * Troca a senha conferindo a atual e encerra as OUTRAS sessões do usuário (outros aparelhos):
     * se alguém tinha a senha antiga e estava logado, perde o acesso. A sessão atual continua.
     */
    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword, String currentSessionId) {
        User user = userService.get(userId);
        checkPassword(user, currentPassword);
        user.changePassword(passwordEncoder.encode(newPassword));
        endSessions(user, currentSessionId);
    }

    // ---------- esqueci minha senha ----------

    /**
     * Manda o link de redefinição, se houver conta com o e-mail. Quem chama recebe sempre a mesma resposta,
     * para que a tela não sirva para descobrir quem tem conta.
     */
    @Transactional
    public void requestPasswordReset(String email) {
        userService.findByEmail(email).ifPresent(user -> {
            String token = codes.issueResetToken(user);
            mailer.send(user.getEmail(), "Redefinir sua senha do Parte Certa", """
                    Olá, %s!

                    Recebemos um pedido para redefinir a senha da sua conta no Parte Certa.
                    Para escolher uma senha nova, abra o link abaixo (vale por 30 minutos e só pode ser usado uma vez):

                    %s/redefinir-senha?token=%s

                    Se não foi você, ignore este e-mail: sua senha continua a mesma.
                    """.formatted(user.getName(), appUrl, token));
        });
    }

    /** Define a senha nova a partir do link do e-mail e encerra todas as sessões abertas da conta. */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = codes.consumeResetToken(token);
        user.changePassword(passwordEncoder.encode(newPassword));
        endSessions(user, null);
    }

    // ---------- verificação em duas etapas ----------

    @Transactional(readOnly = true)
    public boolean isTwoFactorEnabled(Long userId) {
        return userService.get(userId).isTwoFactorEnabled();
    }

    @Transactional
    public void sendLoginCode(Long userId) {
        User user = userService.get(userId);
        String code = codes.issueNumeric(user, Purpose.LOGIN);
        mailer.send(user.getEmail(), code + " é o seu código de acesso ao Parte Certa", """
                Olá, %s!

                Seu código para entrar no Parte Certa é:

                    %s

                Ele vale por 10 minutos. Se não foi você que tentou entrar, troque sua senha: alguém sabe qual é.
                """.formatted(user.getName(), code));
    }

    public void verifyLoginCode(Long userId, String code) {
        codes.verifyNumeric(userId, Purpose.LOGIN, code);
    }

    /** Primeiro passo para ativar: manda um código para provar que o e-mail recebe as mensagens. */
    @Transactional
    public void startTwoFactorSetup(Long userId) {
        User user = userService.get(userId);
        if (user.isTwoFactorEnabled()) {
            throw ApiException.conflict("TWO_FACTOR_ALREADY_ENABLED", "A verificação em duas etapas já está ativa.");
        }
        String code = codes.issueNumeric(user, Purpose.ENABLE_2FA);
        mailer.send(user.getEmail(), code + " é o código para ativar a verificação em duas etapas", """
                Olá, %s!

                Para ativar a verificação em duas etapas no Parte Certa, digite este código:

                    %s

                Ele vale por 10 minutos. Depois de ativar, todo login vai pedir um código enviado para este e-mail.
                """.formatted(user.getName(), code));
    }

    /** {@code noRollbackFor}: a tentativa errada do código precisa ficar gravada (limite de 5). */
    @Transactional(noRollbackFor = ApiException.class)
    public User confirmTwoFactorSetup(Long userId, String code) {
        User user = userService.get(userId);
        if (user.isTwoFactorEnabled()) {
            throw ApiException.conflict("TWO_FACTOR_ALREADY_ENABLED", "A verificação em duas etapas já está ativa.");
        }
        codes.verifyNumeric(userId, Purpose.ENABLE_2FA, code);
        user.enableTwoFactor();
        return user;
    }

    /** Desativar exige a senha: quem pegou uma sessão aberta não consegue tirar a proteção sozinho. */
    @Transactional
    public User disableTwoFactor(Long userId, String password) {
        User user = userService.get(userId);
        checkPassword(user, password);
        user.disableTwoFactor();
        return user;
    }

    private void checkPassword(User user, String password) {
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unprocessable("WRONG_PASSWORD", "A senha está incorreta.");
        }
    }

    /** Encerra as sessões do usuário, menos {@code keepSessionId} (null = todas). */
    private void endSessions(User user, String keepSessionId) {
        sessions.findByPrincipalName(user.getEmail()).keySet().stream()
                .filter(id -> !id.equals(keepSessionId))
                .forEach(sessions::deleteById);
    }
}
