package mg.lagrace.api.clientauth.application;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mg.lagrace.api.booking.application.BookingDetailService;
import mg.lagrace.api.booking.core.Booking;
import mg.lagrace.api.booking.core.BookingLineViewRepository;
import mg.lagrace.api.booking.core.BookingRepository;
import mg.lagrace.api.booking.dto.BookingDetailResponse;
import mg.lagrace.api.clientauth.dto.ClientBookingsResponse;
import mg.lagrace.api.clientauth.dto.ClientFolioResponse;
import mg.lagrace.api.clientauth.dto.ClientMeResponse;
import mg.lagrace.api.customer.Customer;
import mg.lagrace.api.customer.persistence.CustomerRepository;
import mg.lagrace.api.dashboard.BookingBalance;
import mg.lagrace.api.dashboard.persistence.BookingBalanceRepository;
import mg.lagrace.api.exceptions.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientPortalService {
    private final CustomerRepository customers;
    private final BookingRepository bookings;
    private final BookingLineViewRepository bookingLines;
    private final BookingDetailService bookingDetails;
    private final BookingBalanceRepository balances;

    public ClientPortalService(CustomerRepository customers, BookingRepository bookings,
            BookingLineViewRepository bookingLines, BookingDetailService bookingDetails,
            BookingBalanceRepository balances) {
        this.customers = customers;
        this.bookings = bookings;
        this.bookingLines = bookingLines;
        this.bookingDetails = bookingDetails;
        this.balances = balances;
    }

    @Transactional(readOnly = true)
    public ClientMeResponse me(Long customerId) {
        Customer customer = eligibleCustomer(customerId);
        return new ClientMeResponse(customer.getFirstName(), customer.getLastName(), customer.getEmail());
    }

    @Transactional(readOnly = true)
    public ClientBookingsResponse bookings(Long customerId) {
        eligibleCustomer(customerId);
        List<Booking> bookingRows = bookings.findAllByCustomer_IdCustomerOrderByCreatedAtDesc(customerId);
        if (bookingRows.isEmpty()) return new ClientBookingsResponse(List.of());
        Map<Long, List<mg.lagrace.api.dashboard.BookingLineView>> linesByBooking = new HashMap<>();
        bookingLines.findAllForBookings(bookingRows.stream().map(Booking::getIdBooking).toList())
                .forEach(line -> linesByBooking.computeIfAbsent(line.getBookingId(), ignored -> new ArrayList<>()).add(line));
        List<ClientBookingsResponse.Booking> result = bookingRows.stream().map(booking -> {
            List<mg.lagrace.api.dashboard.BookingLineView> lines = linesByBooking.getOrDefault(booking.getIdBooking(), List.of());
            LocalDate start = lines.stream().filter(line -> !"CANCELED".equals(line.getStatusCode()))
                    .map(line -> line.getStartsAt() == null ? null : line.getStartsAt().toLocalDate())
                    .filter(java.util.Objects::nonNull).min(LocalDate::compareTo).orElse(null);
            LocalDate end = lines.stream().filter(line -> !"CANCELED".equals(line.getStatusCode()))
                    .map(line -> line.getEndsAt() == null ? line.getStartsAt() : line.getEndsAt())
                    .filter(java.util.Objects::nonNull).map(java.time.OffsetDateTime::toLocalDate)
                    .max(LocalDate::compareTo).orElse(null);
            return new ClientBookingsResponse.Booking(booking.getRef(), start, end, booking.getStatus().getName());
        }).toList();
        return new ClientBookingsResponse(result);
    }

    @Transactional(readOnly = true)
    public ClientFolioResponse folio(Long customerId, String reference) {
        eligibleCustomer(customerId);
        Booking booking = bookings.findByRef(reference)
                .filter(item -> item.getCustomer() != null && customerId.equals(item.getCustomer().getIdCustomer()))
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));

        BookingDetailResponse detail = bookingDetails.get(booking.getIdBooking());
        BookingBalance balance = balances.findById(booking.getIdBooking())
                .orElseThrow(() -> new IllegalStateException("Solde de réservation indisponible."));
        List<ClientFolioResponse.Service> services = new ArrayList<>();
        for (var line : detail.lines()) {
            if ("CANCELED".equals(line.statusCode())) continue;
            services.add(new ClientFolioResponse.Service(line.type(), line.resourceLabel(),
                    line.checkIn() != null ? line.checkIn() : line.eventDate(), line.checkOut(), line.amount()));
        }
        detail.charges().stream().filter(charge -> !charge.voided() && !Boolean.TRUE.equals(charge.deposit()))
                .map(charge -> new ClientFolioResponse.Service(charge.scopeCode(), charge.label(), null, null, charge.amount()))
                .forEach(services::add);
        detail.others().stream().filter(other -> !other.voided())
                .map(other -> new ClientFolioResponse.Service("ADJUSTMENT", other.label(), null, null, other.amount()))
                .forEach(services::add);

        List<ClientFolioResponse.Payment> payments = detail.payments().stream()
                .map(payment -> new ClientFolioResponse.Payment(payment.kind(), payment.method(),
                        payment.paidAt(), payment.amount()))
                .toList();
        BigDecimal balanceAmount = balance.getBalance() == null ? BigDecimal.ZERO : balance.getBalance();
        return new ClientFolioResponse(booking.getRef(), booking.getStatus().getName(), services, payments,
                balance.getTotal(), balance.getPaid(), balanceAmount, balanceAmount.max(BigDecimal.ZERO),
                balanceAmount.negate().max(BigDecimal.ZERO));
    }

    private Customer eligibleCustomer(Long id) {
        return customers.findById(id).filter(customer -> Boolean.TRUE.equals(customer.getActive())
                        && customer.getMergedInto() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Fiche client introuvable."));
    }
}
