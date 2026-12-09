package mg.lagrace.api.auth.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import mg.lagrace.api.auth.persistence.UserRepository;
import mg.lagrace.api.exceptions.BusinessException;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {
    @Mock private UserRepository users;

    @Test
    void checksPermissionFromAuthenticationWithoutQueryingRepository() {
        PermissionService service = new PermissionService(users);
        var authentication = new UsernamePasswordAuthenticationToken("employee", null,
                List.of(new SimpleGrantedAuthority("PERM_BOOKING_UPDATE")));

        assertTrue(service.isAuthorized(authentication, "BOOKING_UPDATE"));
        assertFalse(service.isAuthorized(authentication, "BOOKING_CANCEL"));
        assertThrows(BusinessException.class, () -> service.require(authentication, "BOOKING_CANCEL"));
        verifyNoInteractions(users);
    }
}