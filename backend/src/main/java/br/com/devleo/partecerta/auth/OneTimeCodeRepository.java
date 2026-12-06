package br.com.devleo.partecerta.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import br.com.devleo.partecerta.auth.OneTimeCode.Purpose;

public interface OneTimeCodeRepository extends JpaRepository<OneTimeCode, Long> {

    /** Códigos ainda não usados de um propósito, do mais novo para o mais antigo. */
    @Query("""
            select c from OneTimeCode c
            where c.user.id = :userId and c.purpose = :purpose and c.usedAt is null
            order by c.createdAt desc, c.id desc
            """)
    List<OneTimeCode> findOpen(Long userId, Purpose purpose);

    @Query("select c from OneTimeCode c join fetch c.user where c.purpose = :purpose and c.codeHash = :codeHash")
    Optional<OneTimeCode> findByPurposeAndHash(Purpose purpose, String codeHash);

    long countByUserIdAndPurposeAndCreatedAtAfter(Long userId, Purpose purpose, Instant after);

    /** Um código novo invalida os anteriores do mesmo propósito: só o último e-mail vale. */
    @Modifying
    @Query("""
            update OneTimeCode c set c.usedAt = :now
            where c.user.id = :userId and c.purpose = :purpose and c.usedAt is null
            """)
    void invalidateOpen(Long userId, Purpose purpose, Instant now);

    @Modifying
    @Query("delete from OneTimeCode c where c.expiresAt < :before")
    int deleteExpiredBefore(Instant before);
}
