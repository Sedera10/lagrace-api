package mg.lagrace.api.contact.persistence;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import mg.lagrace.api.contact.dto.ContactMessageFilters;
import mg.lagrace.api.contact.model.ContactMessage;
import org.springframework.data.jpa.domain.Specification;

/** Filtres de la liste admin : chaque critère est une requête paramétrée (Criteria API). */
public final class ContactMessageSpecifications {
    private ContactMessageSpecifications() { }

    public static Specification<ContactMessage> matching(ContactMessageFilters filters) {
        List<Specification<ContactMessage>> criteria = Stream.of(
                notDeleted(),
                equalTo("status", filters.status()),
                equalTo("subject", filters.subject()),
                equalTo("customerId", filters.customerId()),
                createdFrom(filters.from()),
                createdBefore(filters.to()),
                nameOrEmailContains(filters.search()))
                .filter(Objects::nonNull)
                .toList();
        return Specification.allOf(criteria);
    }

    private static Specification<ContactMessage> notDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    private static Specification<ContactMessage> equalTo(String attribute, Object value) {
        if (value == null) return null;
        return (root, query, cb) -> cb.equal(root.get(attribute), value);
    }

    private static Specification<ContactMessage> createdFrom(LocalDate from) {
        if (from == null) return null;
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), startOf(from));
    }

    private static Specification<ContactMessage> createdBefore(LocalDate to) {
        if (to == null) return null;
        return (root, query, cb) -> cb.lessThan(root.get("createdAt"), startOf(to.plusDays(1)));
    }

    private static Specification<ContactMessage> nameOrEmailContains(String search) {
        if (search == null || search.isBlank()) return null;
        String pattern = "%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("email")), pattern, '\\'),
                cb.like(cb.lower(root.get("fullName")), pattern, '\\'));
    }

    private static OffsetDateTime startOf(LocalDate day) {
        return day.atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
