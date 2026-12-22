package cn.yanzhou.api.controller;

import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.application.dto.BehaviorObservation;
import cn.yanzhou.application.dto.LoginObservation;
import cn.yanzhou.application.port.in.ObservationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/observability")
public class ObservationController {
  private final ObservationUseCase observations;
  private final SessionAccountResolver sessions;

  public ObservationController(ObservationUseCase observations, SessionAccountResolver sessions) {
    this.observations = observations;
    this.sessions = sessions;
  }

  @GetMapping("/logins")
  public List<LoginObservation> logins(HttpServletRequest request,
      @RequestParam(defaultValue = "50") int limit) {
    return observations.recentLogins(sessions.require(request), limit);
  }

  @GetMapping("/behaviors")
  public List<BehaviorObservation> behaviors(HttpServletRequest request,
      @RequestParam(defaultValue = "50") int limit) {
    return observations.recentBehaviors(sessions.require(request), limit);
  }
}
