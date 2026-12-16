package mg.lagrace.api.catalog.pool.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import mg.lagrace.api.catalog.pool.Pool;

public interface PoolRepository extends JpaRepository<Pool, Long> {
	java.util.List<Pool> findAllByOrderByIdPoolAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pool FROM Pool pool WHERE pool.idPool = :poolId")
    Optional<Pool> findForBooking(@Param("poolId") Long poolId);
}
