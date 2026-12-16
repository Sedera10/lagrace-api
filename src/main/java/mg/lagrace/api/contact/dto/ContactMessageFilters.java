package mg.lagrace.api.contact.dto;

import java.time.LocalDate;
import mg.lagrace.api.contact.model.ContactStatus;
import mg.lagrace.api.contact.model.ContactSubject;

public record ContactMessageFilters(ContactStatus status, ContactSubject subject, LocalDate from, LocalDate to,
        Long customerId, String search) { }
