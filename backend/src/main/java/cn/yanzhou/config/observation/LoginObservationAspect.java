package cn.yanzhou.config.observation;

import cn.yanzhou.application.command.LoginCommand;
import cn.yanzhou.application.dto.LoginObservation;
import cn.yanzhou.api.controller.AuthenticationController.TokenResponse;
import cn.yanzhou.api.security.JwtTokenService;
import cn.yanzhou.application.port.in.ObservationUseCase;
import jakarta.servlet.http.HttpServletRequest;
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
  private final JwtTokenService tokens;

  public LoginObservationAspect(ObservationUseCase observations, JwtTokenService tokens) {
    this.observations = observations;
    this.tokens = tokens;
  }

  @Around("execution(* cn.yanzhou.api.controller.AuthenticationController.login(..)) || "
      + "execution(* cn.yanzhou.api.controller.AuthenticationController.token(..)) || "
      + "execution(* cn.yanzhou.api.controller.AuthenticationController.logout(..))")
  public Object observe(ProceedingJoinPoint point) throws Throwable {
    Instant occurredAt = Instant.now();
    long started = System.nanoTime();
    HttpServletRequest request = ObservationContext.request();
    String existingUser = null;
    String existingSessionId = null;
    String bearerTokenId = null;
    if (request != null) {
      var session = request.getSession(false);
      if (session != null) {
        existingUser = ObservationContext.account((String) session.getAttribute("user"));
        existingSessionId = session.getId();
      }
      String authorization = request.getHeader("Authorization");
      if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
        try {
          JwtTokenService.Identity identity = tokens.identity(authorization.substring(7).trim());
          bearerTokenId = identity.tokenId();
          existingUser = ObservationContext.account(identity.subject());
        } catch (RuntimeException error) {
          bearerTokenId = null;
        }
      }
    }
    String capturedUser = existingUser;
    String capturedSessionId = existingSessionId;
    String capturedBearerTokenId = bearerTokenId;
    Throwable failure = null;
    Object result = null;
    try {
      result = point.proceed();
      return result;
    } catch (Throwable error) {
      failure = error;
      throw error;
    } finally {
      Throwable outcome = failure;
      Object completed = result;
      ObservationContext.safely(LOG, () -> observations.recordLogin(
          observation(point, request, completed, outcome, started, occurredAt,
              capturedUser, capturedSessionId, capturedBearerTokenId)));
    }
  }

  private LoginObservation observation(ProceedingJoinPoint point, HttpServletRequest request,
      Object result, Throwable failure, long started, Instant occurredAt,
      String existingUser, String existingSessionId, String bearerTokenId) {
    String method = point.getSignature().getName();
    boolean logout = method.equals("logout");
    LoginCommand command = null;
    for (Object argument : point.getArgs()) {
      if (argument instanceof LoginCommand login) command = login;
    }
    TokenResponse tokenResponse = result instanceof TokenResponse token ? token : null;
    String username = command != null ? ObservationContext.account(command.login())
        : tokenResponse != null ? tokenResponse.user().login() : existingUser;
    String userId = failure == null || logout ? username : null;
    String action = logout ? "logout" : "login";
    boolean succeeded = failure == null;
    String failReason = ObservationContext.failureReason(failure);
    String channel = method.equals("token") || logout && bearerTokenId != null ? "JWT" : "SESSION";
    String sessionId = logout ? (bearerTokenId == null ? existingSessionId : bearerTokenId) : null;
    if (tokenResponse != null) {
      try {
        sessionId = tokens.identity(tokenResponse.accessToken()).tokenId();
      } catch (RuntimeException error) {
        LOG.debug("Could not extract JWT identifier for login observation.");
      }
    }
    String userAgent = request == null ? null : ObservationContext.bounded(request.getHeader("User-Agent"), 512);
    var client = ObservationContext.clientDetails(userAgent);
    Instant now = Instant.now();
    return new LoginObservation(userId, username, action, 1, succeeded, failReason,
        request == null ? null : ObservationContext.bounded(request.getRemoteAddr(), 45),
        null, userAgent, client.deviceType(), null, client.os(), client.browser(), null,
        ObservationContext.bounded(sessionId, 512), channel, ObservationContext.duration(started),
        ObservationContext.requestId(), occurredAt, now, now);
  }
}
