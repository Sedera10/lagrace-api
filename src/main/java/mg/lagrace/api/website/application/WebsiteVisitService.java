package mg.lagrace.api.website.application;

import java.time.OffsetDateTime;
import mg.lagrace.api.exceptions.ResourceNotFoundException;
import mg.lagrace.api.website.model.Visit;
import mg.lagrace.api.website.model.Visitor;
import mg.lagrace.api.website.persistence.VisitRepository;
import mg.lagrace.api.website.persistence.VisitorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebsiteVisitService {
    private final VisitorRepository visitors;
    private final VisitRepository visits;

    public WebsiteVisitService(VisitorRepository visitors, VisitRepository visits) {
        this.visitors = visitors;
        this.visits = visits;
    }

    @Transactional
    public Long start(String ipAddress, String userAgent, String hostname, String referrer) {
        Visitor visitor = visitors.findMatchingVisitor(ipAddress, userAgent, hostname)
                .orElseGet(() -> {
                    Visitor created = new Visitor();
                    created.setIpAddress(ipAddress);
                    created.setUserAgent(userAgent);
                    created.setHostname(hostname);
                    return visitors.save(created);
                });

        Visit visit = new Visit();
        visit.setVisitor(visitor);
        visit.setReferrer(referrer);
        return visits.save(visit).getId();
    }

    @Transactional
    public void end(Long visitId) {
        Visit visit = visits.findById(visitId)
                .orElseThrow(() -> new ResourceNotFoundException("Visite introuvable."));
        if (visit.getEndedAt() == null) {
            visit.setEndedAt(OffsetDateTime.now());
        }
    }
}
