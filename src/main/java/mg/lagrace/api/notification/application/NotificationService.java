package mg.lagrace.api.notification.application;

import java.time.OffsetDateTime;
import mg.lagrace.api.booking.core.BookingRepository;
import mg.lagrace.api.exceptions.ResourceNotFoundException;
import mg.lagrace.api.notification.dto.AdminCountersResponse;
import mg.lagrace.api.notification.dto.NotificationResponse;
import mg.lagrace.api.notification.model.Notification;
import mg.lagrace.api.notification.model.NotificationType;
import mg.lagrace.api.notification.persistence.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private static final String PENDING_BOOKING_STATUS = "PENDING";

    private final NotificationRepository notifications;
    private final BookingRepository bookings;

    public NotificationService(NotificationRepository notifications, BookingRepository bookings) {
        this.notifications = notifications;
        this.bookings = bookings;
    }

    /** Appelée dans la transaction qui enregistre le message : les deux lignes sont créées ensemble. */
    @Transactional
    public void notifyContactMessage(Long contactMessageId, String title, String body) {
        Notification notification = newNotification(NotificationType.CONTACT_MESSAGE, title, body);
        notification.setContactMessageId(contactMessageId);
        notifications.save(notification);
    }

    /** Appelée dans la transaction qui crée la réservation publique. */
    @Transactional
    public void notifyWebsiteBooking(Long bookingId, String title, String body) {
        Notification notification = newNotification(NotificationType.WEBSITE_BOOKING, title, body);
        notification.setBookingId(bookingId);
        notifications.save(notification);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> findLatest(int page, int size) {
        return notifications.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), clampSize(size)))
                .map(NotificationResponse::toNotificationResponse);
    }

    @Transactional(readOnly = true)
    public AdminCountersResponse countBadges() {
        return new AdminCountersResponse(notifications.countByReadAtIsNull(),
                bookings.countByStatus_Code(PENDING_BOOKING_STATUS));
    }

    @Transactional
    public NotificationResponse markAsRead(Long id) {
        Notification notification = findRequired(id);
        if (notification.getReadAt() == null) notification.setReadAt(OffsetDateTime.now());
        return NotificationResponse.toNotificationResponse(notification);
    }

    @Transactional
    public int markAllAsRead() {
        return notifications.markAllAsRead(OffsetDateTime.now());
    }

    @Transactional
    public void delete(Long id) {
        notifications.delete(findRequired(id));
    }

    private Notification findRequired(Long id) {
        return notifications.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification introuvable."));
    }

    private static Notification newNotification(NotificationType type, String title, String body) {
        Notification notification = new Notification();
        notification.setType(type);
        notification.setTitle(title.length() > 150 ? title.substring(0, 150) : title);
        notification.setBody(body);
        return notification;
    }

    private static int clampSize(int size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
