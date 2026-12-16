package mg.lagrace.api.notification.persistence;

import java.time.OffsetDateTime;
import mg.lagrace.api.notification.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByReadAtIsNull();

    @Modifying
    @Query("update Notification n set n.readAt = :readAt where n.readAt is null")
    int markAllAsRead(@Param("readAt") OffsetDateTime readAt);
}
