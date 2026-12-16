package mg.lagrace.api.catalog.space;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface SpaceRepository extends JpaRepository<Space, Long> {
    boolean existsByName(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT space FROM Space space WHERE space.idSpace = :spaceId")
    Optional<Space> findForBooking(@Param("spaceId") Long spaceId);
}
