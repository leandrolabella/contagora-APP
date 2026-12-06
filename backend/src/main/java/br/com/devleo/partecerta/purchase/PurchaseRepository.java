package br.com.devleo.partecerta.purchase;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    boolean existsByCardId(Long cardId);

    @Query("select count(p) > 0 from Purchase p join p.people person where person.id = :personId")
    boolean existsByPersonId(Long personId);

    @Query("""
            select distinct p from Purchase p
            left join fetch p.installments
            where p.card.id = :cardId
            order by p.purchaseDate desc, p.id desc
            """)
    List<Purchase> findAllByCardIdWithDetails(Long cardId);

    @Query("""
            select p from Purchase p
            join fetch p.card c
            left join fetch p.installments
            where p.id = :id and c.user.id = :userId
            """)
    Optional<Purchase> findByIdAndUserIdWithDetails(Long id, Long userId);
}
