package mg.lagrace.api.notification.web;

import mg.lagrace.api.notification.application.NotificationService;
import mg.lagrace.api.notification.dto.AdminCountersResponse;
import mg.lagrace.api.notification.dto.NotificationResponse;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Notifications de l'admin : routes protégées par le JWT du personnel (règle par défaut de SecurityConfig). */
@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<NotificationResponse>>> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(notifications.findLatest(page, size)));
    }

    @GetMapping("/counters")
    public ResponseEntity<ApiResponse<AdminCountersResponse>> counters() {
        return ResponseEntity.ok(ApiResponse.success(notifications.countBadges()));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(notifications.markAsRead(id)));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<ApiResponse<Integer>> markAllAsRead() {
        return ResponseEntity.ok(ApiResponse.success(notifications.markAllAsRead()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        notifications.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Notification supprimée."));
    }
}
