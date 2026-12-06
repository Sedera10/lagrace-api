package mg.lagrace.api.auth.application;

import java.util.Arrays;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import mg.lagrace.api.auth.persistence.UserRepository;
import mg.lagrace.api.exceptions.BusinessException;

@Service
public class PermissionService {
    public static final String PERMISSION_AUTHORITY_PREFIX = "PERM_";

    private final UserRepository users;

    public PermissionService(UserRepository users) {
        this.users = users;
    }

    public List<String> permissionsFor(String username) {
        return users.findActivePermissionCodesByUsername(username);
    }

    public boolean isAuthorized(Authentication authentication, String permissionCode) {
        if (authentication == null || !authentication.isAuthenticated()) return false;
        String authority = PERMISSION_AUTHORITY_PREFIX + permissionCode;
        return authentication.getAuthorities().contains(new SimpleGrantedAuthority(authority));
    }

    public boolean isAuthorized(String username, String permissionCode) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return username != null && username.equals(authentication == null ? null : authentication.getName())
                && isAuthorized(authentication, permissionCode);
    }

    public void require(Authentication authentication, String... permissionCodes) {
        for (String permissionCode : permissionCodes) {
            if (!isAuthorized(authentication, permissionCode)) {
                throw new BusinessException("FORBIDDEN",
                        "Vous n'avez pas la permission requise pour effectuer cette action.");
            }
        }
    }

    public void requireField(Authentication authentication, String field, String... permissionCodes) {
        for (String permissionCode : permissionCodes) {
            if (!isAuthorized(authentication, permissionCode)) {
                throw new BusinessException("FORBIDDEN",
                        "Vous n'avez pas la permission requise pour effectuer cette action.", field);
            }
        }
    }

    public void require(String username, String field, String... permissionCodes) {
        for (String permissionCode : permissionCodes) {
            if (!isAuthorized(username, permissionCode)) {
                throw new BusinessException("FORBIDDEN",
                        "Vous n'avez pas la permission requise pour effectuer cette action.", field);
            }
        }
    }

    public boolean hasAny(Authentication authentication, String... permissionCodes) {
        return Arrays.stream(permissionCodes).anyMatch(code -> isAuthorized(authentication, code));
    }
}
