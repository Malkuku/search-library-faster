package com.kat.common.utils;

import com.kat.common.constants.AuthConstants;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtil {
    private final String secret;
    private final Duration expiration;

    public JwtUtil(
            @Value(AuthConstants.JWT_SECRET_PROPERTY) String secret,
            @Value(AuthConstants.JWT_EXPIRATION_PROPERTY) Duration expiration
    ) {
        this.secret = secret;
        this.expiration = expiration;
    }

    public String generateToken(String subject, Map<String, ?> claims) {
        Date now = new Date();
        Date expiresAt = Date.from(now.toInstant().plus(expiration));

        return Jwts.builder()
                .subject(subject)
                .claims(new HashMap<>(claims))
                .issuedAt(now)
                .expiration(expiresAt)
                .signWith(signingKey(), Jwts.SIG.HS256)
                .compact();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public <T> T getClaim(String token, String claimName, Class<T> type) {
        return parseClaims(token).get(claimName, type);
    }

    public boolean isValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public String getUserId(String token) {
        return parseClaims(token).getSubject();
    }

    private SecretKey signingKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
