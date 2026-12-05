package org.abduljaleel.knowledge.service;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.abduljaleel.knowledge.model.Role;
import org.abduljaleel.knowledge.service.JwtService;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    private static final String SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private final JwtService service = new JwtService(SECRET);
    private final UUID id = UUID.randomUUID();

    @Test
    void validTokenProvidesTheUserIdentityAndRole() {
        var user = service.validateToken(token("campusdesk-auth", "campusdesk-api", "LEARNER", 60000, SECRET));
        assertEquals(id, user.getId());
        assertEquals("learner@test.fr", user.getEmail());
        assertEquals(Role.LEARNER, user.getRole());
    }

    @Test
    void expiredTokenIsRejected() {
        assertThrows(JwtException.class,
                () -> service.validateToken(token("campusdesk-auth", "campusdesk-api", "LEARNER", -1000, SECRET)));
    }

    @Test
    void tokenWithAnotherSignatureIsRejected() {
        String otherSecret = "YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODk=";
        assertThrows(JwtException.class,
                () -> service.validateToken(token("campusdesk-auth", "campusdesk-api", "LEARNER", 60000, otherSecret)));
    }

    @Test
    void tokenWithAnotherIssuerIsRejected() {
        assertThrows(JwtException.class,
                () -> service.validateToken(token("other-auth", "campusdesk-api", "LEARNER", 60000, SECRET)));
    }

    @Test
    void tokenWithAnotherAudienceIsRejected() {
        assertThrows(JwtException.class,
                () -> service.validateToken(token("campusdesk-auth", "other-api", "LEARNER", 60000, SECRET)));
    }

    @Test
    void missingExpirationIsRejected() {
        String token = Jwts.builder().subject(id.toString()).claim("email", "learner@test.fr")
                .claim("role", "LEARNER").issuer("campusdesk-auth").audience().add("campusdesk-api").and()
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)), Jwts.SIG.HS256).compact();
        assertThrows(JwtException.class, () -> service.validateToken(token));
    }

    private String token(String issuer, String audience, String role, long lifetime, String secret) {
        return Jwts.builder().subject(id.toString()).claim("email", "learner@test.fr").claim("role", role)
                .issuer(issuer).audience().add(audience).and()
                .expiration(new Date(System.currentTimeMillis() + lifetime))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)), Jwts.SIG.HS256).compact();
    }
}
