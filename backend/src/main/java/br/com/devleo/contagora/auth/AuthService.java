package br.com.devleo.contagora.auth;

import br.com.devleo.contagora.common.error.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.devleo.contagora.auth.AuthDtos.RegisterRequest;
import br.com.devleo.contagora.user.User;
import br.com.devleo.contagora.user.UserService;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder,
            FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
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
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.unprocessable("WRONG_PASSWORD", "A senha atual está incorreta.");
        }
        user.changePassword(passwordEncoder.encode(newPassword));
        sessions.findByPrincipalName(user.getEmail()).keySet().stream()
                .filter(id -> !id.equals(currentSessionId))
                .forEach(sessions::deleteById);
    }
}
