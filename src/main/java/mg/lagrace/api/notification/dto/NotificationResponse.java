package mg.lagrace.api.notification.dto;

import java.time.OffsetDateTime;
import mg.lagrace.api.notification.model.Notification;

public record NotificationResponse(Long id, String type, String title, String body, Long contactMessageId,
        Long bookingId, boolean read, OffsetDateTime readAt, OffsetDateTime createdAt) {

    public static NotificationResponse toNotificationResponse(Notification entity) {
        return new NotificationResponse(entity.getId(), entity.getType().name(), entity.getTitle(), entity.getBody(),
                entity.getContactMessageId(), entity.getBookingId(), entity.getReadAt() != null,
                entity.getReadAt(), entity.getCreatedAt());
    }
}
