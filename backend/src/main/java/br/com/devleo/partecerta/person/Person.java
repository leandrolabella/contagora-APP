package br.com.devleo.partecerta.person;

import java.time.Instant;

import br.com.devleo.partecerta.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * Alguém que faz compras nos cartões do usuário (mãe, irmão...).
 * O próprio usuário também é uma Person, com {@code owner = true}, criada junto com a conta.
 */
@Entity
@Table(name = "person")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Person {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    private String name;

    private boolean owner;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    public Person(User user, String name, boolean owner) {
        this.user = user;
        this.name = name;
        this.owner = owner;
    }

    public void rename(String name) {
        this.name = name;
    }
}
