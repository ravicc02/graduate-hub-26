package cn.yanzhou.domain.port;

import cn.yanzhou.domain.model.BehaviorEvent;
import cn.yanzhou.domain.model.LoginLog;
import java.util.List;

public interface ObservationRepository {
  void appendLogin(LoginLog log);
  void appendBehavior(BehaviorEvent event);
  List<LoginLog> recentLogins(int limit);
  List<BehaviorEvent> recentBehaviors(int limit);
}
