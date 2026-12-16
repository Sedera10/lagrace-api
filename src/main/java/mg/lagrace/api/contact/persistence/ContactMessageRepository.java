package mg.lagrace.api.contact.persistence;

import java.util.Optional;
import mg.lagrace.api.contact.model.ContactMessage;
import mg.lagrace.api.contact.model.ContactStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ContactMessageRepository
        extends JpaRepository<ContactMessage, Long>, JpaSpecificationExecutor<ContactMessage> {

    Optional<ContactMessage> findByIdAndDeletedAtIsNull(Long id);

    Page<ContactMessage> findByCustomerIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    long countByStatusAndDeletedAtIsNull(ContactStatus status);
}
