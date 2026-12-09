package mg.lagrace.api.clientauth.persistence;

import java.time.Instant;
import java.util.Optional;
import mg.lagrace.api.clientauth.model.ClientWebSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientWebSessionRepository extends JpaRepository<ClientWebSession, String> {
    @EntityGraph(attributePaths = "customer")
    Optional<ClientWebSession> findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(String tokenHash, Instant now);

    @Modifying
    @Query("update ClientWebSession session set session.revokedAt = :now "
            + "where session.tokenHash = :tokenHash and session.revokedAt is null")
    int revoke(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    long deleteByExpiresAtBefore(Instant before);
}
