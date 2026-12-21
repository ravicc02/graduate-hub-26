package cn.yanzhou.application.port.in;

import java.time.Instant;

public interface TokenRevocationUseCase {
  void revoke(String tokenId, Instant expiresAt);

  boolean isRevoked(String tokenId);
}
