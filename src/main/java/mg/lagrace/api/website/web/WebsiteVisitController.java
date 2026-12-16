package mg.lagrace.api.website.web;

import jakarta.servlet.http.HttpServletRequest;
import mg.lagrace.api.shared.api.ApiResponse;
import mg.lagrace.api.website.application.WebsiteVisitService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/public/visits")
public class WebsiteVisitController {
    private final WebsiteVisitService visits;

    public WebsiteVisitController(WebsiteVisitService visits) {
        this.visits = visits;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<VisitStartedResponse>> start(HttpServletRequest request) {
        Long visitId = visits.start(request.getRemoteAddr(), request.getHeader("User-Agent"),
                request.getServerName(), request.getHeader("Referer"));
        return ResponseEntity.ok(ApiResponse.success(new VisitStartedResponse(visitId)));
    }

    @PatchMapping("/{visitId}/end")
    public ResponseEntity<ApiResponse<Void>> end(@PathVariable Long visitId) {
        visits.end(visitId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    public record VisitStartedResponse(Long visitId) { }
}
