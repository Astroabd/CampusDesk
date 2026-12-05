package org.abduljaleel.authentication.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    private final JwtService jwtService = new JwtService(SECRET, 900000);

    @Test
    void generatedTokenContainsTheUserIdentity() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("sam@campusdesk.test");
        user.setRole(Role.LEARNER);

        String token = jwtService.generateToken(user);
        Claims claims = jwtService.extractClaims(token);

        assertEquals(user.getId().toString(), claims.getSubject());
        assertEquals(user.getEmail(), claims.get("email", String.class));
        assertEquals("LEARNER", claims.get("role", String.class));
        assertTrue(claims.getExpiration().after(new Date()));
        assertEquals(900, jwtService.getExpiresInSeconds());
    }

    @Test
    void invalidTokenIsRejected() {
        assertThrows(
                JwtException.class,
                () -> jwtService.extractClaims("invalid-token")
        );
    }

    @Test
    void expiredTokenIsRejected() {
        String token = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("email", "sam@campusdesk.test")
                .issuer("campusdesk-auth")
                .audience().add("campusdesk-api").and()
                .expiration(new Date(System.currentTimeMillis() - 10000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)))
                .compact();

        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.extractClaims(token)
        );
    }
}