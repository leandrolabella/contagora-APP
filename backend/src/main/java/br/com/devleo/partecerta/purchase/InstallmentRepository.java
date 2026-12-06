package br.com.devleo.partecerta.purchase;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InstallmentRepository extends JpaRepository<Installment, Long> {

    /** Parcelas de uma fatura de um cartão. {@code statementMonth} é sempre o dia 1 do mês. */
    @Query("""
            select i from Installment i
            join fetch i.purchase p
            left join fetch p.people
            join fetch p.card c
            where c.id = :cardId and c.user.id = :userId and i.statementMonth = :statementMonth
            order by p.purchaseDate, p.id
            """)
    List<Installment> findStatementOfCard(Long userId, Long cardId, LocalDate statementMonth);

    /** Parcelas de todas as faturas do usuário que vencem no mês. */
    @Query("""
            select i from Installment i
            join fetch i.purchase p
            left join fetch p.people
            join fetch p.card c
            where c.user.id = :userId and i.statementMonth = :statementMonth
            order by lower(c.nickname), p.purchaseDate, p.id
            """)
    List<Installment> findStatementOfUser(Long userId, LocalDate statementMonth);
}
