package cn.yanzhou.config.observation;

import cn.yanzhou.application.command.LoginCommand;
import cn.yanzhou.application.dto.LoginObservation;
import cn.yanzhou.application.observation.TrackLogin;
import cn.yanzhou.application.port.in.ObservationUseCase;
import java.time.Instant;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class LoginObservationAspect {
  private static final Logger LOG = LoggerFactory.getLogger(LoginObservationAspect.class);
  private final ObservationUseCase observations;

  public LoginObservationAspect(ObservationUseCase observations) { this.observations = observations; }

  @Around("@annotation(tracking)")
  public Object observe(ProceedingJoinPoint point, TrackLogin tracking) throws Throwable {
    Instant occurredAt = Instant.now();
    long started = System.nanoTime();
    Throwable failure = null;
    try {
      return point.proceed();
    } catch (Throwable error) {
      failure = error;
      throw error;
    } finally {
      Throwable outcome = failure;
      ObservationContext.safely(LOG, () -> {
        String attempted = null;
        for (Object argument : point.getArgs()) {
          if (argument instanceof LoginCommand command) attempted = ObservationContext.account(command.login());
        }
        String actor = outcome == null ? attempted : null;
        observations.recordLogin(new LoginObservation(attempted, actor, tracking.value().name(),
            outcome == null, ObservationContext.errorCode(outcome), ObservationContext.duration(started),
            ObservationContext.requestId(), occurredAt));
      });
    }
  }
}
