package br.com.devleo.partecerta.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import br.com.devleo.partecerta.user.User;

/**
 * O "principal" guardado na sessão. É serializado na tabela spring_session_attributes,
 * então carrega só o mínimo (id, e-mail, nome), nunca a entidade JPA.
 * Nos controllers: {@code @AuthenticationPrincipal AuthenticatedUser me}.
 */
public final class AuthenticatedUser implements UserDetails, CredentialsContainer {

    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String email;
    private final String name;
    private String passwordHash;   // só existe durante o login; apagado logo depois (eraseCredentials)

    public AuthenticatedUser(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.name = user.getName();
        this.passwordHash = user.getPasswordHash();
    }

    public Long id() {
        return id;
    }

    public String email() {
        return email;
    }

    public String name() {
        return name;
    }

    /** O "username" do Spring Security é o e-mail; vira o principal_name da tabela spring_session. */
    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }
}
