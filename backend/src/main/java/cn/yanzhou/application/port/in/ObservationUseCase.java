package cn.yanzhou.application.port.in;

import cn.yanzhou.application.dto.BehaviorObservation;
import cn.yanzhou.application.dto.LoginObservation;
import java.util.List;

public interface ObservationUseCase {
  void recordLogin(LoginObservation observation);
  void recordBehavior(BehaviorObservation observation);
  List<LoginObservation> recentLogins(String actorLogin, int limit);
  List<BehaviorObservation> recentBehaviors(String actorLogin, int limit);
}
