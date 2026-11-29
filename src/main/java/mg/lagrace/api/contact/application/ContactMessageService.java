package mg.lagrace.api.contact.application;

import java.time.OffsetDateTime;
import java.util.function.Consumer;
import mg.lagrace.api.contact.dto.ContactMessageFilters;
import mg.lagrace.api.contact.dto.ContactMessageInput;
import mg.lagrace.api.contact.dto.ContactMessageResponse;
import mg.lagrace.api.contact.model.ContactMessage;
import mg.lagrace.api.contact.model.ContactStatus;
import mg.lagrace.api.contact.persistence.ContactMessageRepository;
import mg.lagrace.api.contact.persistence.ContactMessageSpecifications;
import mg.lagrace.api.exceptions.ResourceNotFoundException;
import mg.lagrace.api.notification.application.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactMessageService {
    private final ContactMessageRepository messages;
    private final NotificationService notifications;

    public ContactMessageService(ContactMessageRepository messages, NotificationService notifications) {
        this.messages = messages;
        this.notifications = notifications;
    }

    /** Enregistre le message et sa notification dans la même transaction. */
    @Transactional
    public ContactMessageResponse create(ContactMessageInput input, Long customerId) {
        ContactMessage saved = messages.save(toEntity(input, customerId));
        notifications.notifyContactMessage(saved.getId(), notificationTitle(saved), notificationBody(saved));
        return ContactMessageResponse.toContactResponse(saved);
    }

    @Transactional(readOnly = true)
    public ContactMessageResponse findById(Long id) {
        return ContactMessageResponse.toContactResponse(findRequired(id));
    }

    @Transactional(readOnly = true)
    public Page<ContactMessageResponse> findAll(ContactMessageFilters filters, Pageable pageable) {
        return messages.findAll(ContactMessageSpecifications.matching(filters), newestFirst(pageable))
                .map(ContactMessageResponse::toContactResponse);
    }

    @Transactional(readOnly = true)
    public Page<ContactMessageResponse> findByCustomerId(Long customerId, Pageable pageable) {
        return messages.findByCustomerIdAndDeletedAtIsNullOrderByCreatedAtDesc(customerId, pageable)
                .map(ContactMessageResponse::toContactResponse);
    }

    @Transactional(readOnly = true)
    public long countUnread() {
        return messages.countByStatusAndDeletedAtIsNull(ContactStatus.NEW);
    }

    @Transactional
    public ContactMessageResponse markAsRead(Long id) {
        return updateMessage(id, message -> {
            if (message.getReadAt() == null) message.setReadAt(OffsetDateTime.now());
            if (message.getStatus() == ContactStatus.NEW) message.setStatus(ContactStatus.READ);
        });
    }

    @Transactional
    public ContactMessageResponse markAsReplied(Long id) {
        return updateMessage(id, message -> {
            OffsetDateTime now = OffsetDateTime.now();
            if (message.getReadAt() == null) message.setReadAt(now);
            message.setRepliedAt(now);
            message.setStatus(ContactStatus.REPLIED);
        });
    }

    @Transactional
    public ContactMessageResponse archive(Long id) {
        return updateMessage(id, message -> message.setStatus(ContactStatus.ARCHIVED));
    }

    @Transactional
    public void delete(Long id) {
        findRequired(id).setDeletedAt(OffsetDateTime.now());
    }

    private ContactMessageResponse updateMessage(Long id, Consumer<ContactMessage> change) {
        ContactMessage message = findRequired(id);
        change.accept(message);
        return ContactMessageResponse.toContactResponse(messages.saveAndFlush(message));
    }

    private ContactMessage findRequired(Long id) {
        return messages.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Message de contact introuvable."));
    }

    private static ContactMessage toEntity(ContactMessageInput input, Long customerId) {
        ContactMessage message = new ContactMessage();
        message.setCustomerId(customerId);
        message.setFullName(input.fullName());
        message.setEmail(input.email());
        message.setPhone(input.phone());
        message.setSubject(input.subject());
        message.setMessage(input.message());
        return message;
    }

    private static Pageable newestFirst(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private static String notificationTitle(ContactMessage message) {
        return "Nouveau message : " + message.getSubject().label();
    }

    private static String notificationBody(ContactMessage message) {
        String contact = message.getPhone() == null ? message.getEmail() : message.getEmail() + " · " + message.getPhone();
        return message.getFullName() + " (" + contact + ")\n\n" + message.getMessage();
    }
}
