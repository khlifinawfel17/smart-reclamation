package tn.pfa.smart_reclamation.security;

import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.exception.InvalidTokenException;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-ms}") long expirationMs) {
        if (expirationMs <= 0) {
            throw new IllegalStateException("app.jwt.expiration-ms doit etre strictement positif");
        }
        try {
            // Le secret est une chaine Base64 qui doit representer au moins 32 octets (256 bits)
            this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        } catch (RuntimeException e) {
            // Volontairement sans details : on ne repete jamais le secret dans un message
            throw new IllegalStateException("app.jwt.secret invalide : une chaine Base64 de 32 octets minimum est attendue");
        }
        this.expirationMs = expirationMs;
    }

    // Le token contient uniquement des informations non sensibles : jamais de mot de passe ni d'email
    public String generateToken(AppUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("userId", user.getId())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(key)
                .compact();
    }

    public record Identity(String username, long userId) {}

    public Identity identity(String token) {
        Claims claims = parseClaims(token);
        Object id = claims.get("userId");
        Object subject = claims.get("sub");
        if (!(subject instanceof String username) || username.isBlank() || claims.getExpiration() == null
                || !(id instanceof Long || id instanceof Integer) || ((Number) id).longValue() <= 0) {
            throw new InvalidTokenException("Jeton invalide.");
        }
        return new Identity(username, ((Number) id).longValue());
    }

    public String extractUsername(String token) {
        return identity(token).username();
    }

    public String extractRole(String token) {
        return parseClaims(token).get("role", String.class);
    }

    public boolean isTokenValid(String token) {
        try {
            identity(token);
            return true;
        } catch (InvalidTokenException e) {
            return false;
        }
    }

    // Verifie la signature ET la date d'expiration ; toute anomalie devient une InvalidTokenException
    private Claims parseClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new InvalidTokenException("Le jeton a expiré.");
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException("Jeton invalide.");
        }
    }
}