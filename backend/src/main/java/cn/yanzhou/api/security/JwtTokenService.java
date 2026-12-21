package cn.yanzhou.api.security;

import static cn.yanzhou.domain.policy.Checks.check;

import cn.yanzhou.application.dto.UserView;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
  private final Key key;
  private final long ttlSeconds;

  public JwtTokenService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.ttl-seconds:3600}") long ttlSeconds) {
    check(secret != null && secret.getBytes(StandardCharsets.UTF_8).length >= 32, "JWT 密钥至少需要 32 字节");
    check(ttlSeconds >= 300 && ttlSeconds <= 86400, "JWT 有效期必须在 5 分钟到 24 小时之间");
    this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    this.ttlSeconds = ttlSeconds;
  }

  public Token issue(UserView user) {
    Instant now = Instant.now();
    String value =
        Jwts.builder()
            .id(UUID.randomUUID().toString())
            .subject(user.login())
            .claim("role", user.role())
            .claim("department", user.department())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(ttlSeconds)))
            .signWith(key)
            .compact();
    return new Token(value, "Bearer", ttlSeconds);
  }

  public String subject(String token) {
    Claims claims =
        Jwts.parser().verifyWith((javax.crypto.SecretKey) key).build().parseSignedClaims(token).getPayload();
    return claims.getSubject();
  }

  public record Token(String accessToken, String tokenType, long expiresIn) {}
}
