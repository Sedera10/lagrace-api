package mg.lagrace.api.reference.system.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mg.lagrace.api.auth.application.PermissionService;
import mg.lagrace.api.reference.HotelSettings;
import mg.lagrace.api.reference.system.application.HotelSettingsService;
import mg.lagrace.api.reference.system.dto.HotelSettingsRequest;
import mg.lagrace.api.shared.api.ApiResponse;

@RestController
@RequestMapping("/hotel-settings")
public class HotelSettingsController {

    private static final String ACCESS_MANAGE = "ACCESS_MANAGE";

    private final HotelSettingsService settings;
    private final PermissionService permissions;

    public HotelSettingsController(HotelSettingsService settings, PermissionService permissions) {
        this.settings = settings;
        this.permissions = permissions;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<HotelSettings>> get(Authentication authentication) {
        permissions.require(authentication, ACCESS_MANAGE);
        return ResponseEntity.ok(ApiResponse.success(settings.get()));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<HotelSettings>> update(
            @Valid @RequestBody HotelSettingsRequest request,
            Authentication authentication) {
        permissions.require(authentication, ACCESS_MANAGE);
        return ResponseEntity.ok(ApiResponse.success(settings.update(request), "Paramètres de l'hôtel mis à jour."));
    }
}
