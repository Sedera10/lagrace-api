package mg.lagrace.api.reference.system.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import mg.lagrace.api.auth.Role;
import mg.lagrace.api.auth.application.PermissionService;
import mg.lagrace.api.auth.dto.user.UserResponse;
import mg.lagrace.api.reference.CalendarDay;
import mg.lagrace.api.reference.system.application.SystemConfigService;
import mg.lagrace.api.reference.system.dto.CalendarDayRequest;
import mg.lagrace.api.reference.system.dto.RoleRequest;
import mg.lagrace.api.reference.system.dto.UserRequest;
import mg.lagrace.api.shared.api.ApiResponse;

@RestController
@RequestMapping("/system-configs")
public class SystemConfigController {

    private static final String USER_MANAGE = "USER_MANAGE";
    private static final String ACCESS_MANAGE = "ACCESS_MANAGE";

    private final SystemConfigService service;
    private final PermissionService permissions;

    public SystemConfigController(SystemConfigService service, PermissionService permissions) {
        this.service = service;
        this.permissions = permissions;
    }

    // ===================== JOURS DU CALENDRIER =====================

    @GetMapping("/calendar-days")
    public ResponseEntity<ApiResponse<List<CalendarDay>>> days(
            @RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end) {
        return ResponseEntity.ok(ApiResponse.success(service.getCalendarDays(start, end)));
    }

    @PutMapping("/calendar-days")
    public ResponseEntity<ApiResponse<CalendarDay>> day(@RequestBody CalendarDayRequest r) {
        return ResponseEntity.ok(ApiResponse.success(service.updateCalendarDay(r)));
    }

    @PutMapping("/calendar-days/{day}")
    public ResponseEntity<ApiResponse<CalendarDay>> updateDay(
            @PathVariable LocalDate day,
            @RequestBody CalendarDayRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateCalendarDay(new CalendarDayRequest(day, request.holiday()))));
    }

    // ===================== RÔLES =====================

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<Role>>> roles() {
        return ResponseEntity.ok(ApiResponse.success(service.getRoles()));
    }

    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<Role>> addRole(
            @RequestBody RoleRequest r,
            Authentication authentication) {
        permissions.require(authentication, ACCESS_MANAGE);
        return created(service.addRole(r));
    }

    @PutMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<Role>> updateRole(
            @PathVariable Long id,
            @RequestBody RoleRequest r,
            Authentication authentication) {
        permissions.require(authentication, ACCESS_MANAGE);
        return ResponseEntity.ok(ApiResponse.success(service.updateRole(id, r)));
    }

    @DeleteMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRole(@PathVariable Long id, Authentication authentication) {
        permissions.require(authentication, ACCESS_MANAGE);
        service.deleteRole(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    // ===================== UTILISATEURS =====================

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserResponse>>> users() {
        return ResponseEntity.ok(ApiResponse.success(service.getUsers()));
    }

    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserResponse>> addUser(
            @RequestBody UserRequest r,
            Authentication authentication) {
        permissions.require(authentication, USER_MANAGE);
        return created(service.addUser(r));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @RequestBody UserRequest r,
            Authentication authentication) {
        permissions.require(authentication, USER_MANAGE);
        return ResponseEntity.ok(ApiResponse.success(service.updateUser(id, r)));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id, Authentication authentication) {
        permissions.require(authentication, USER_MANAGE);
        service.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    private <T> ResponseEntity<ApiResponse<T>> created(T value) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(value));
    }
}
