package cn.yanzhou.api.security;

import static cn.yanzhou.domain.policy.Checks.check;

import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.application.port.in.TokenRevocationUseCase;
import cn.yanzhou.domain.exception.BusinessException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
  private final SecretKey key;
  private final long ttlSeconds;
  private final TokenRevocationUseCase revocations;

  public JwtTokenService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.ttl-seconds:3600}") long ttlSeconds,
      TokenRevocationUseCase revocations) {
    check(
        secret != null && secret.getBytes(StandardCharsets.UTF_8).length >= 32, "JWT 密钥至少需要 32 字节");
    check(ttlSeconds >= 300 && ttlSeconds <= 86400, "JWT 有效期必须在 5 分钟到 24 小时之间");
    this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    this.ttlSeconds = ttlSeconds;
    this.revocations = revocations;
  }

  public Token issue(UserView user, long authenticationVersion) {
    Instant now = Instant.now();
    String value =
        Jwts.builder()
            .id(UUID.randomUUID().toString())
            .subject(user.login())
            .claim("role", user.role())
            .claim("department", user.department())
            .claim("authVersion", authenticationVersion)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(ttlSeconds)))
            .signWith(key)
            .compact();
    return new Token(value, "Bearer", ttlSeconds);
  }

  public Identity identity(String token) {
    Identity identity = parse(token);
    if (revocations.isRevoked(identity.tokenId()))
      throw new BusinessException(401, "Bearer Token 已撤销");
    return identity;
  }

  public void revoke(String token) {
    Identity identity = parse(token);
    revocations.revoke(identity.tokenId(), identity.expiresAt());
  }

  private Identity parse(String token) {
    Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    Number version = claims.get("authVersion", Number.class);
    if (claims.getId() == null
        || claims.getSubject() == null
        || claims.getSubject().isBlank()
        || claims.getExpiration() == null
        || version == null
        || version.longValue() < 0) throw new BusinessException(401, "登录令牌已更新，请重新登录");
    return new Identity(
        claims.getSubject(),
        version.longValue(),
        claims.getId(),
        claims.getExpiration().toInstant());
  }

  public record Token(String accessToken, String tokenType, long expiresIn) {}

  public record Identity(
      String subject, long authenticationVersion, String tokenId, Instant expiresAt) {}
}
