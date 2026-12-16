package com.campus.events.security;

import com.campus.events.config.AppProperties;
import com.campus.events.model.Role;
import com.campus.events.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for token handling (REQ-2, TC-SC-08). */
class JwtServiceTest {
    private User user() {
        User u = new User();
        u.setId("u1");
        u.setRole(Role.ORGANIZER);
        return u;
    }

    @Test
    void validTokenReturnsUserId() {
        JwtService jwt = new JwtService(new AppProperties());
        assertEquals("u1", jwt.verifyAndGetUserId(jwt.create(user())));
    }

    @Test
    void alteredTokenIsRejected() {
        JwtService jwt = new JwtService(new AppProperties());
        String t = jwt.create(user());
        String altered = t.substring(0, t.length() - 3) + "abc";
        assertThrows(ApiException.class, () -> jwt.verifyAndGetUserId(altered));
    }

    @Test
    void expiredTokenIsRejected() {
        AppProperties p = new AppProperties();
        p.setJwtTtlMinutes(-5);
        JwtService jwt = new JwtService(p);
        assertThrows(ApiException.class, () -> jwt.verifyAndGetUserId(jwt.create(user())));
    }

    @Test
    void tokenSignedWithOtherSecretIsRejected() {
        AppProperties other = new AppProperties();
        other.setJwtSecret("a-completely-different-secret-value-123456");
        String t = new JwtService(other).create(user());
        assertThrows(ApiException.class, () -> new JwtService(new AppProperties()).verifyAndGetUserId(t));
    }
}
