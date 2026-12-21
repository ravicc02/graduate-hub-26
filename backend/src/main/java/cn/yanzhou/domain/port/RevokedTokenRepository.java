package cn.yanzhou.domain.port;

import java.time.Instant;

public interface RevokedTokenRepository {
  void revoke(String tokenId, Instant expiresAt);

  boolean isRevoked(String tokenId);
}
