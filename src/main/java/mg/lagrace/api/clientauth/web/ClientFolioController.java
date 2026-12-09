package mg.lagrace.api.clientauth.web;

import mg.lagrace.api.booking.application.BookingDetailService;
import mg.lagrace.api.booking.core.BookingRepository;
import mg.lagrace.api.booking.dto.BookingDetailResponse;
import mg.lagrace.api.customer.application.CustomerService;
import mg.lagrace.api.customer.dto.CustomerBookingsResponse;
import mg.lagrace.api.exceptions.ResourceNotFoundException;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/client/folios")
public class ClientFolioController {
    private final CustomerService customers;
    private final BookingRepository bookings;
    private final BookingDetailService details;

    public ClientFolioController(CustomerService customers, BookingRepository bookings, BookingDetailService details) {
        this.customers = customers;
        this.bookings = bookings;
        this.details = details;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CustomerBookingsResponse>> list(Authentication authentication,
            @RequestParam(required = false) String status, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to, @RequestParam(required = false) String service,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "periodStart,desc") String sort) {
        Long customerId = principal(authentication).customerId();
        return ResponseEntity.ok(ApiResponse.success(customers.bookings(customerId, status, from, to, service,
                page, size, sort)));
    }

    @GetMapping("/{bookingId}")
    public ResponseEntity<ApiResponse<BookingDetailResponse>> detail(@PathVariable Long bookingId,
            Authentication authentication) {
        Long customerId = principal(authentication).customerId();
        var booking = bookings.findById(bookingId)
                .filter(item -> item.getCustomer() != null && customerId.equals(item.getCustomer().getIdCustomer()))
                .orElseThrow(() -> new ResourceNotFoundException("Dossier introuvable."));
        return ResponseEntity.ok(ApiResponse.success(details.get(booking.getIdBooking())));
    }

    private ClientPrincipal principal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ClientPrincipal principal))
            throw new org.springframework.security.access.AccessDeniedException("Session client requise.");
        return principal;
    }
}
