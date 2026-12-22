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
    jdbc.update("INSERT INTO login_logs(user_id,username,action,login_type,login_status,fail_reason,"
        + "ip,ip_location,user_agent,device_type,device_id,os,browser,app_version,session_id,"
        + "attempted_login,actor_login,channel,succeeded,error_code,duration_ms,request_id,"
        + "occurred_at,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        log.userId(), log.username(), log.action(), log.loginType(), log.loginStatus(),
        log.failReason(), log.ip(), log.ipLocation(), log.userAgent(), log.deviceType(),
        log.deviceId(), log.os(), log.browser(), log.appVersion(), log.sessionId(),
        log.username(), log.userId(), log.channel(), log.loginStatus(), log.failReason(),
        log.durationMs(), log.requestId(), Timestamp.from(log.occurredAt()),
        Timestamp.from(log.createdAt()), Timestamp.from(log.updatedAt()));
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
        (rs, row) -> new LoginLog(rs.getLong("id"), rs.getString("user_id"),
            rs.getString("username"), rs.getString("action"),
            (Integer) rs.getObject("login_type"), rs.getBoolean("login_status"),
            rs.getString("fail_reason"), rs.getString("ip"), rs.getString("ip_location"),
            rs.getString("user_agent"), rs.getString("device_type"), rs.getString("device_id"),
            rs.getString("os"), rs.getString("browser"), rs.getString("app_version"),
            rs.getString("session_id"), rs.getString("channel"), rs.getLong("duration_ms"),
            rs.getString("request_id"), rs.getTimestamp("occurred_at").toInstant(),
            rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()), limit);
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
