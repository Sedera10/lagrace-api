package mg.lagrace.api.clientauth.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record ClientFolioResponse(String reference, String status, List<Service> services,
        List<Payment> payments, BigDecimal totalInvoiced, BigDecimal totalPaid, BigDecimal balance,
        BigDecimal amountDue, BigDecimal amountToRefund) {
    public record Service(String type, String label, LocalDate startDate, LocalDate endDate,
            BigDecimal amount) { }
    public record Payment(String kind, String method, OffsetDateTime paidAt, BigDecimal amount) { }
}
