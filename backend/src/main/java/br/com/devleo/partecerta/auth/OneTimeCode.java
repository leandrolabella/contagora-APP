package br.com.devleo.partecerta.auth;

import java.time.Instant;

import br.com.devleo.partecerta.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Código ou token de uso único enviado por e-mail. Guarda só o hash; o valor em claro só existe no e-mail. */
@Entity
@Table(name = "one_time_code")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OneTimeCode {

    public enum Purpose {
        PASSWORD_RESET, LOGIN, ENABLE_2FA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    private Purpose purpose;

    private String codeHash;

    private Instant expiresAt;

    private int attempts;

    private Instant usedAt;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    OneTimeCode(User user, Purpose purpose, String codeHash, Instant expiresAt) {
        this.user = user;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    /** Conta uma tentativa e devolve quantas já foram feitas. */
    int registerAttempt() {
        return ++attempts;
    }

    void markUsed(Instant now) {
        this.usedAt = now;
    }
}
