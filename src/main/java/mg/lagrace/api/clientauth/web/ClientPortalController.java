package mg.lagrace.api.clientauth.web;

import mg.lagrace.api.clientauth.application.ClientPortalService;
import mg.lagrace.api.clientauth.dto.ClientBookingsResponse;
import mg.lagrace.api.clientauth.dto.ClientFolioResponse;
import mg.lagrace.api.clientauth.dto.ClientMeResponse;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/client")
public class ClientPortalController {
    private final ClientPortalService portal;

    public ClientPortalController(ClientPortalService portal) {
        this.portal = portal;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ClientMeResponse>> me(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(portal.me(principal(authentication).customerId())));
    }

    @GetMapping("/bookings")
    public ResponseEntity<ApiResponse<ClientBookingsResponse>> bookings(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(portal.bookings(principal(authentication).customerId())));
    }

    @GetMapping("/bookings/{reference}/folio")
    public ResponseEntity<ApiResponse<ClientFolioResponse>> folio(@PathVariable String reference,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                portal.folio(principal(authentication).customerId(), reference)));
    }

    private ClientPrincipal principal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ClientPrincipal client)) {
            throw new org.springframework.security.access.AccessDeniedException("Session client requise.");
        }
        return client;
    }
}
