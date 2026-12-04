package vn.cuahangdientu.storeapi.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey key;
    private final JwtParser parser;
    private final long expirationMinutes;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes.");
        }
        if (expirationMinutes < 1) {
            throw new IllegalArgumentException("JWT_EXPIRATION_MINUTES must be positive.");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.parser = Jwts.parser().verifyWith(key).build();
        this.expirationMinutes = expirationMinutes;
    }

    public String issueToken(UserPrincipal principal) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(Long.toString(principal.userId()))
                .claim("username", principal.username())
                .claim("roles", principal.roles())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationMinutes * 60)))
                .signWith(key)
                .compact();
    }

    public UserPrincipal parseToken(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();

        List<?> roleClaims = claims.get("roles", List.class);
        List<String> roles = roleClaims == null
                ? List.of()
                : roleClaims.stream().map(String::valueOf).toList();
        return new UserPrincipal(
                Long.parseLong(claims.getSubject()),
                claims.get("username", String.class),
                roles);
    }
}
