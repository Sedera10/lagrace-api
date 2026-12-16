package mg.lagrace.api.clientauth.persistence;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import mg.lagrace.api.clientauth.model.ClientAuthChallenge;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientAuthChallengeRepository extends JpaRepository<ClientAuthChallenge, Long> {
    java.util.Optional<ClientAuthChallenge> findFirstByEmailNormalizedOrderByCreatedAtDesc(String emailNormalized);
    long countByEmailNormalizedAndCreatedAtAfter(String emailNormalized, Instant after);
    long countByIpHashAndCreatedAtAfter(String ipHash, Instant after);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select challenge from ClientAuthChallenge challenge
            where challenge.emailNormalized = :email
              and challenge.consumedAt is null
              and challenge.invalidatedAt is null
            order by challenge.createdAt desc
            """)
    List<ClientAuthChallenge> findActiveForUpdate(@Param("email") String email, Pageable pageable);

    @Modifying
    @Query("update ClientAuthChallenge challenge set challenge.invalidatedAt = :now "
            + "where challenge.emailNormalized = :email and challenge.consumedAt is null "
            + "and challenge.invalidatedAt is null")
    int invalidateActive(@Param("email") String email, @Param("now") Instant now);

    long deleteByCreatedAtBefore(Instant before);
}
