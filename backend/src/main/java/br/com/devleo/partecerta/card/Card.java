package br.com.devleo.partecerta.card;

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

/**
 * Cartão de crédito do usuário.
 * {@code closingDay}: dia em que a fatura fecha (compras a partir desse dia vão para a próxima).
 * {@code dueDay}: dia de vencimento da fatura. Em meses mais curtos, os dois são limitados ao último dia do mês.
 */
@Entity
@Table(name = "card")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    private String nickname;

    @Enumerated(EnumType.STRING)
    private CardBrand brand;

    private int closingDay;

    private int dueDay;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    public Card(User user, String nickname, CardBrand brand, int closingDay, int dueDay) {
        this.user = user;
        update(nickname, brand, closingDay, dueDay);
    }

    public void update(String nickname, CardBrand brand, int closingDay, int dueDay) {
        this.nickname = nickname;
        this.brand = brand;
        this.closingDay = closingDay;
        this.dueDay = dueDay;
    }
}
