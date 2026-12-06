package mg.lagrace.api.auth.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import mg.lagrace.api.jwt.JwtUtil;

class JwtUtilTest {
    @Test
    void tokenContainsSignedPermissionClaim() {
        JwtUtil jwtUtil = new JwtUtil("0123456789abcdef0123456789abcdef", 60_000);
        String token = jwtUtil.generateToken("employee", List.of("BOOKING_READ", "BOOKING_UPDATE"));

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("employee", jwtUtil.extractUsername(token));
        assertEquals(List.of("BOOKING_READ", "BOOKING_UPDATE"), jwtUtil.extractPermissions(token));
    }
}