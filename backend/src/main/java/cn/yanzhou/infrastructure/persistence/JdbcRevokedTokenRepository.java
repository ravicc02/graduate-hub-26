package cn.yanzhou.infrastructure.persistence;

import cn.yanzhou.domain.port.RevokedTokenRepository;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRevokedTokenRepository implements RevokedTokenRepository {
  private final JdbcTemplate jdbc;

  public JdbcRevokedTokenRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void revoke(String tokenId, Instant expiresAt) {
    jdbc.update("DELETE FROM revoked_tokens WHERE expires_at<=?", Timestamp.from(Instant.now()));
    jdbc.update(
        "INSERT INTO revoked_tokens(token_id,expires_at) VALUES(?,?) ON DUPLICATE KEY UPDATE"
            + " token_id=token_id",
        tokenId,
        Timestamp.from(expiresAt));
  }

  @Override
  public boolean isRevoked(String tokenId) {
    return jdbc.queryForObject(
            "SELECT COUNT(*) FROM revoked_tokens WHERE token_id=?", Integer.class, tokenId)
        > 0;
  }
}
