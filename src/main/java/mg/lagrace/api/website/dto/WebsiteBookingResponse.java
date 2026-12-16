package mg.lagrace.api.website.dto;

import java.math.BigDecimal;
import java.util.List;
import mg.lagrace.api.booking.core.BookingOrigin;

public record WebsiteBookingResponse(Long bookingId, String reference, String status,
        BookingOrigin origin, BigDecimal total, List<LineSummary> lines) {
    public record LineSummary(String type, String label, BigDecimal total) { }
}
