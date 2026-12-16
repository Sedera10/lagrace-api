package mg.lagrace.api.clientauth.dto;

import java.time.LocalDate;
import java.util.List;

public record ClientBookingsResponse(List<Booking> bookings) {
    public record Booking(String reference, LocalDate startDate, LocalDate endDate, String status) { }
}
