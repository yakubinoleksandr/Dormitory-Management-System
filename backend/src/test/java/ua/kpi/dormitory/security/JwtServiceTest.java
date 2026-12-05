package ua.kpi.dormitory.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** FR-19, NFR-04: JWT приймається лише з дійсним підписом і до закінчення строку дії. */
class JwtServiceTest {
    private static final String SECRET = "unit-test-secret-unit-test-secret-0123456789";

    @Test
    void issuedTokenIsParsedWithSubjectAndRole() {
        JwtService jwt = new JwtService(SECRET, 60);
        Optional<Claims> claims = jwt.parse(jwt.issue(42L, "ROLE_MANAGER"));
        assertTrue(claims.isPresent());
        assertEquals("42", claims.get().getSubject());
        assertEquals("ROLE_MANAGER", claims.get().get("role", String.class));
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, 60);
        String token = jwt.issue(1L, "ROLE_RESIDENT");
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        assertTrue(jwt.parse(tampered).isEmpty());
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String foreign = new JwtService("another-secret-another-secret-0123456789ab", 60).issue(1L, "ROLE_ADMIN");
        assertTrue(new JwtService(SECRET, 60).parse(foreign).isEmpty());
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, -1);   // строк дії закінчився хвилину тому
        assertTrue(jwt.parse(jwt.issue(1L, "ROLE_ADMIN")).isEmpty());
    }

    @Test
    void garbageIsRejected() {
        JwtService jwt = new JwtService(SECRET, 60);
        assertTrue(jwt.parse("not-a-jwt").isEmpty());
        assertTrue(jwt.parse("").isEmpty());
    }
}
