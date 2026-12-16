package mg.lagrace.api.contact.dto;

import java.time.OffsetDateTime;
import mg.lagrace.api.contact.model.ContactMessage;

public record ContactMessageResponse(Long id, Long customerId, String fullName, String email, String phone,
        String subject, String subjectLabel, String message, String status, OffsetDateTime readAt,
        OffsetDateTime repliedAt, OffsetDateTime createdAt, OffsetDateTime updatedAt) {

    public static ContactMessageResponse toContactResponse(ContactMessage entity) {
        return new ContactMessageResponse(entity.getId(), entity.getCustomerId(), entity.getFullName(),
                entity.getEmail(), entity.getPhone(), entity.getSubject().name(), entity.getSubject().label(),
                entity.getMessage(), entity.getStatus().name(), entity.getReadAt(), entity.getRepliedAt(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
