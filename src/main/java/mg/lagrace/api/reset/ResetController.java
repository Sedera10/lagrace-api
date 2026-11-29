package mg.lagrace.api.reset;

import static mg.lagrace.api.reset.ResetModels.*;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mg.lagrace.api.shared.api.ApiResponse;

@RestController
@RequestMapping("/data-reset")
public class ResetController {
    private final ResetService service;

    public ResetController(ResetService service) { this.service = service; }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<PreviewResponse>> preview(@RequestBody PreviewRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(service.preview(request, authentication.getName())));
    }

    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<ExecutionResponse>> execute(@RequestBody ExecuteRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(service.execute(request, authentication.getName()),
                "Réinitialisation terminée."));
    }
}
