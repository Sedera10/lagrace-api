package mg.lagrace.api.contact.web;

import java.time.LocalDate;
import mg.lagrace.api.contact.application.ContactMessageService;
import mg.lagrace.api.contact.dto.ContactMessageFilters;
import mg.lagrace.api.contact.dto.ContactMessageResponse;
import mg.lagrace.api.contact.model.ContactStatus;
import mg.lagrace.api.contact.model.ContactSubject;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consultation et gestion des messages de contact : réservé au personnel (JWT, règle par défaut). */
@RestController
@RequestMapping("/contact-messages")
public class ContactMessageController {
    private final ContactMessageService messages;

    public ContactMessageController(ContactMessageService messages) {
        this.messages = messages;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ContactMessageResponse>>> list(
            @RequestParam(required = false) ContactStatus status,
            @RequestParam(required = false) ContactSubject subject,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var filters = new ContactMessageFilters(status, subject, from, to, customerId, q);
        return ResponseEntity.ok(ApiResponse.success(messages.findAll(filters, pageOf(page, size))));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<Long>> countUnread() {
        return ResponseEntity.ok(ApiResponse.success(messages.countUnread()));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<Page<ContactMessageResponse>>> byCustomer(@PathVariable Long customerId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(messages.findByCustomerId(customerId, pageOf(page, size))));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> detail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(messages.findById(id)));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(messages.markAsRead(id)));
    }

    @PatchMapping("/{id}/replied")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> markAsReplied(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(messages.markAsReplied(id)));
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> archive(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(messages.archive(id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        messages.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Message supprimé."));
    }

    private static PageRequest pageOf(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
    }
}
