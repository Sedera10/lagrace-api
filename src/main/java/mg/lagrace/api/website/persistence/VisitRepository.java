package mg.lagrace.api.website.persistence;

import mg.lagrace.api.website.model.Visit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VisitRepository extends JpaRepository<Visit, Long> { }
