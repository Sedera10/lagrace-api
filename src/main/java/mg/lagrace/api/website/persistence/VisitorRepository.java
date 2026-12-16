package mg.lagrace.api.website.persistence;

import java.util.Optional;
import mg.lagrace.api.website.model.Visitor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VisitorRepository extends JpaRepository<Visitor, Long> {
    @Query(value = "SELECT * FROM visitor v "
            + "WHERE v.ip_address IS NOT DISTINCT FROM CAST(:ip AS inet) "
            + "AND v.user_agent IS NOT DISTINCT FROM :userAgent "
            + "AND v.hostname IS NOT DISTINCT FROM :hostname "
            + "ORDER BY v.created_at DESC LIMIT 1", nativeQuery = true)
    Optional<Visitor> findMatchingVisitor(@Param("ip") String ipAddress,
            @Param("userAgent") String userAgent, @Param("hostname") String hostname);
}
