package mg.lagrace.api.customer.persistence;

import mg.lagrace.api.employee.Document;
import mg.lagrace.api.reference.Nationality;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mg.lagrace.api.customer.Customer;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
	@Query(value = """
		SELECT customer.* FROM customer
		WHERE customer.is_active = true AND customer.merged_into_id IS NULL
			AND LOWER(TRIM(COALESCE(customer.email, ''))) = :email
			AND EXISTS (
				SELECT 1 FROM booking b
				WHERE b.customer_id = customer.id_customer
					AND (
						EXISTS (SELECT 1 FROM booking_room br WHERE br.booking_id = b.id_booking)
						OR EXISTS (SELECT 1 FROM booking_pool bp WHERE bp.booking_id = b.id_booking)
						OR EXISTS (SELECT 1 FROM booking_meeting_room bmr WHERE bmr.booking_id = b.id_booking)
						OR EXISTS (SELECT 1 FROM booking_space bs WHERE bs.booking_id = b.id_booking)
					)
			)
		ORDER BY customer.id_customer
		""", nativeQuery = true)
	List<Customer> findClientAuthCandidates(@Param("email") String email);

	Optional<Customer> findByDocument_IdDocumentAndIdentificationNumber(
			Long documentId, String identificationNumber);

	@Query("""
		SELECT customer FROM Customer customer
		LEFT JOIN FETCH customer.document
		LEFT JOIN FETCH customer.nationality
		WHERE customer.active = true AND customer.mergedInto IS NULL
			AND customer.idCustomer <> :walkInCustomerId
			AND (
				LOWER(CONCAT(CONCAT(COALESCE(customer.lastName, ''), ' '), COALESCE(customer.firstName, '')))
				LIKE LOWER(CONCAT('%', :term, '%'))
			OR LOWER(CONCAT(CONCAT(COALESCE(customer.firstName, ''), ' '), COALESCE(customer.lastName, '')))
				LIKE LOWER(CONCAT('%', :term, '%'))
			OR LOWER(COALESCE(customer.phone, '')) LIKE LOWER(CONCAT('%', :term, '%'))
			OR LOWER(COALESCE(customer.email, '')) LIKE LOWER(CONCAT('%', :term, '%'))
			OR LOWER(COALESCE(customer.identificationNumber, '')) LIKE LOWER(CONCAT('%', :term, '%')))
		ORDER BY customer.lastName, customer.firstName, customer.idCustomer
		""")
	List<Customer> searchForAutocomplete(@Param("term") String term,
			@Param("walkInCustomerId") Long walkInCustomerId, Pageable pageable);
}
