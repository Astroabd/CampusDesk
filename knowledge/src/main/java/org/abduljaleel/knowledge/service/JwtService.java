package org.abduljaleel.knowledge.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.abduljaleel.knowledge.model.Role;
import org.abduljaleel.knowledge.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.UUID;

@Service
public class JwtService {
    private final SecretKey signingKey;

    public JwtService(@Value("${jwt.secret}") String secret) {
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    public AuthenticatedUser validateToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer("campusdesk-auth")
                .requireAudience("campusdesk-api")
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String subject = claims.getSubject();
        String email = claims.get("email", String.class);
        String role = claims.get("role", String.class);
        if (claims.getExpiration() == null || subject == null || email == null || role == null) {
            throw new JwtException("Required token claims are missing.");
        }
        return new AuthenticatedUser(UUID.fromString(subject), email, Role.valueOf(role));
    }
}
