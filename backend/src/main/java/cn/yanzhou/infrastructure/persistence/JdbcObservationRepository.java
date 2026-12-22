package cn.yanzhou.infrastructure.persistence;

import cn.yanzhou.domain.model.BehaviorEvent;
import cn.yanzhou.domain.model.LoginLog;
import cn.yanzhou.domain.port.ObservationRepository;
import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcObservationRepository implements ObservationRepository {
  private final JdbcTemplate jdbc;

  public JdbcObservationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

  @Override
  public void appendLogin(LoginLog log) {
    jdbc.update("INSERT INTO login_logs(attempted_login,actor_login,channel,succeeded,error_code,"
        + "duration_ms,request_id,occurred_at) VALUES(?,?,?,?,?,?,?,?)",
        log.attemptedLogin(), log.actorLogin(), log.channel(), log.succeeded(), log.errorCode(),
        log.durationMs(), log.requestId(), Timestamp.from(log.occurredAt()));
  }

  @Override
  public void appendBehavior(BehaviorEvent event) {
    jdbc.update("INSERT INTO behavior_events(actor_login,event_name,succeeded,error_code,duration_ms,"
        + "request_id,properties,occurred_at) VALUES(?,?,?,?,?,?,?,?)",
        event.actorLogin(), event.eventName(), event.succeeded(), event.errorCode(), event.durationMs(),
        event.requestId(), event.properties(), Timestamp.from(event.occurredAt()));
  }

  @Override
  public List<LoginLog> recentLogins(int limit) {
    return jdbc.query("SELECT * FROM login_logs ORDER BY occurred_at DESC,id DESC LIMIT ?",
        (rs, row) -> new LoginLog(rs.getLong("id"), rs.getString("attempted_login"),
            rs.getString("actor_login"), rs.getString("channel"), rs.getBoolean("succeeded"),
            rs.getString("error_code"), rs.getLong("duration_ms"), rs.getString("request_id"),
            rs.getTimestamp("occurred_at").toInstant()), limit);
  }

  @Override
  public List<BehaviorEvent> recentBehaviors(int limit) {
    return jdbc.query("SELECT * FROM behavior_events ORDER BY occurred_at DESC,id DESC LIMIT ?",
        (rs, row) -> new BehaviorEvent(rs.getLong("id"), rs.getString("actor_login"),
            rs.getString("event_name"), rs.getBoolean("succeeded"), rs.getString("error_code"),
            rs.getLong("duration_ms"), rs.getString("request_id"), rs.getString("properties"),
            rs.getTimestamp("occurred_at").toInstant()), limit);
  }
}
