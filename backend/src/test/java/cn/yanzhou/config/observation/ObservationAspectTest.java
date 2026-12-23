package cn.yanzhou.config.observation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.api.controller.AuthenticationController.TokenResponse;
import cn.yanzhou.api.security.JwtTokenService;
import cn.yanzhou.application.command.*;
import cn.yanzhou.application.dto.*;
import cn.yanzhou.application.observation.*;
import cn.yanzhou.application.port.in.ObservationUseCase;
import cn.yanzhou.application.port.in.AccountUseCase;
import cn.yanzhou.api.controller.AuthenticationController;
import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.domain.exception.BusinessException;
import cn.yanzhou.application.dto.LoginResult;
import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.infrastructure.catalog.ResourceCatalogRepository;
import cn.yanzhou.infrastructure.serialization.JacksonDocumentCodec;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import java.lang.reflect.Method;

class ObservationAspectTest {
  private final ObservationUseCase observations = mock(ObservationUseCase.class);
  private final JwtTokenService tokens = mock(JwtTokenService.class);

  @AfterEach
  void clearRequest() { RequestContextHolder.resetRequestAttributes(); }

  @Test
  void authenticationEntryPointsDeclareTrackLoginAndPasswordChangeDoesNot() throws Exception {
    Method login = AuthenticationController.class.getDeclaredMethod(
        "login", jakarta.servlet.http.HttpServletRequest.class, LoginCommand.class);
    Method token = AuthenticationController.class.getDeclaredMethod("token", LoginCommand.class);
    Method logout = AuthenticationController.class.getDeclaredMethod(
        "logout", jakarta.servlet.http.HttpServletRequest.class);
    Method password = AuthenticationController.class.getDeclaredMethod(
        "password", jakarta.servlet.http.HttpServletRequest.class, PasswordCommand.class);

    assertEquals(TrackLogin.Action.LOGIN, login.getAnnotation(TrackLogin.class).action());
    assertEquals(TrackLogin.Channel.SESSION, login.getAnnotation(TrackLogin.class).channel());
    assertEquals(TrackLogin.Channel.JWT, token.getAnnotation(TrackLogin.class).channel());
    assertEquals(TrackLogin.Action.LOGOUT, logout.getAnnotation(TrackLogin.class).action());
    assertNull(password.getAnnotation(TrackLogin.class));
  }

  private Probe proxy() throws Exception {
    var factory = new AspectJProxyFactory(new Probe());
    factory.addAspect(new BehaviorObservationAspect(observations,
        new JacksonDocumentCodec(new ObjectMapper()), new ResourceCatalogRepository()));
    return factory.getProxy();
  }

  private AuthenticationController authenticationProxy() {
    AccountUseCase accounts = mock(AccountUseCase.class);
    when(accounts.login(any())).thenAnswer(invocation -> {
      LoginCommand command = invocation.getArgument(0);
      if (!command.login().equals("admin")) throw new BusinessException("private failure message");
      return new LoginResult(new UserView("admin", "管理员", "A", "", true), 3);
    });
    when(tokens.issue(any(), anyLong())).thenReturn(new JwtTokenService.Token("secret-access-token", "Bearer", 3600));
    var target = new AuthenticationController(accounts, mock(SessionAccountResolver.class), tokens);
    var factory = new AspectJProxyFactory(target);
    factory.addAspect(new LoginObservationAspect(observations, tokens));
    return factory.getProxy();
  }

  @Test
  void jwtAndSessionLoginUseTheSameRequestIdWithoutStoringSecrets() throws Exception {
    var request = new MockHttpServletRequest();
    request.addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36");
    request.setRemoteAddr("192.0.2.10");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    var probe = authenticationProxy();
    probe.token(new LoginCommand("admin", "sensitive-password"));
    probe.login(request, new LoginCommand("admin", "sensitive-password"));
    var capture = ArgumentCaptor.forClass(LoginObservation.class);
    verify(observations, times(2)).recordLogin(capture.capture());
    var jwt = capture.getAllValues().get(0);
    var session = capture.getAllValues().get(1);
    assertTrue(jwt.loginStatus());
    assertEquals("admin", jwt.username());
    assertEquals("admin", jwt.userId());
    assertEquals("login", jwt.action());
    assertEquals(1, jwt.loginType());
    assertEquals("JWT", jwt.channel());
    assertEquals("SESSION", session.channel());
    assertEquals("192.0.2.10", jwt.ip());
    assertEquals("PC", jwt.deviceType());
    assertEquals("Windows", jwt.os());
    assertEquals("Chrome", jwt.browser());
    assertTrue(jwt.userAgent().contains("Chrome/131.0"));
    assertNotNull(jwt.createdAt());
    assertEquals(jwt.createdAt(), jwt.updatedAt());
    assertNull(jwt.ipLocation());
    assertNull(jwt.deviceId());
    assertNull(jwt.appVersion());
    assertEquals(jwt.requestId(), session.requestId());
    assertDoesNotThrow(() -> UUID.fromString(jwt.requestId()));
    assertTrue(jwt.durationMs() >= 0);
    assertFalse(jwt.toString().contains("sensitive-password"));
    assertFalse(jwt.toString().contains("secret-access-token"));
  }

  @Test
  void failedLoginIsLoggedAndRethrowsTheOriginalException() throws Exception {
    var probe = authenticationProxy();
    var failure = assertThrows(BusinessException.class, () -> probe.token(new LoginCommand("missing", "sensitive-password")));
    assertEquals("private failure message", failure.getMessage());
    var capture = ArgumentCaptor.forClass(LoginObservation.class);
    verify(observations).recordLogin(capture.capture());
    var log = capture.getValue();
    assertEquals("missing", log.username());
    assertNull(log.userId());
    assertFalse(log.loginStatus());
    assertEquals("private failure message", log.failReason());
    assertFalse(log.toString().contains("sensitive-password"));
  }

  @Test
  void logoutIsCapturedWithActionAccountAndTokenIdentifierOnly() {
    var request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer opaque-token");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    var session = request.getSession(true);
    session.setAttribute("user", "admin");
    when(tokens.identity("opaque-token")).thenReturn(new JwtTokenService.Identity(
        "admin", 3, "safe-token-id", java.time.Instant.now().plusSeconds(1200)));
    var probe = authenticationProxy();

    probe.logout(request);

    var capture = ArgumentCaptor.forClass(LoginObservation.class);
    verify(observations).recordLogin(capture.capture());
    var event = capture.getValue();
    assertEquals("logout", event.action());
    assertEquals("admin", event.userId());
    assertEquals("admin", event.username());
    assertEquals("safe-token-id", event.sessionId());
    assertEquals("JWT", event.channel());
    assertTrue(event.loginStatus());
    assertFalse(event.toString().contains("opaque-token"));
  }

  @Test
  void recordTrackingKeepsOnlyWhitelistedCountsNotNotesDataIdsOrArbitraryOperations() throws Exception {
    proxy().execute("admin", List.of(
        new RecordCommand("save", "campus", null, 0, Map.of("password", "private-form"), "private-note"),
        new RecordCommand("private-operation", "private-module", 45L, 0, Map.of(), "private-note")));
    var capture = ArgumentCaptor.forClass(BehaviorObservation.class);
    verify(observations).recordBehavior(capture.capture());
    var event = capture.getValue();
    assertEquals("RECORD_COMMAND", event.eventName());
    assertEquals("admin", event.actorLogin());
    assertTrue(event.succeeded());
    var json = new ObjectMapper().readTree(event.properties());
    assertEquals(2, json.get("commandCount").asInt());
    assertEquals(1, json.get("operationCounts").get("save").asInt());
    assertEquals(1, json.get("operationCounts").get("unknown").asInt());
    assertFalse(event.toString().contains("private"));
    assertFalse(event.properties().contains("45"));
  }

  @Test
  void workspaceAndBatchReturnTheirOriginalResultsAndRecordAggregateValues() throws Exception {
    var probe = proxy();
    assertNotNull(probe.workspace("admin"));
    assertEquals(3, probe.batch("admin", new BatchCommand("schedule", 99L, List.of(1L, 2L))));
    var capture = ArgumentCaptor.forClass(BehaviorObservation.class);
    verify(observations, times(2)).recordBehavior(capture.capture());
    assertTrue(capture.getAllValues().get(0).properties().contains("visibleRecordCount"));
    var batch = new ObjectMapper().readTree(capture.getAllValues().get(1).properties());
    assertEquals("schedule", batch.get("operation").asText());
    assertEquals(2, batch.get("selectedCount").asInt());
    assertEquals(3, batch.get("affectedCount").asInt());
    assertFalse(batch.has("ids"));
    assertFalse(batch.has("rule"));
  }

  @Test
  void persistenceFailureNeverReplacesBusinessSuccessOrBusinessFailure() throws Exception {
    doThrow(new IllegalStateException("private database error")).when(observations).recordLogin(any());
    doThrow(new IllegalStateException("private database error")).when(observations).recordBehavior(any());
    var authentication = authenticationProxy();
    assertEquals("Bearer", authentication.token(new LoginCommand("admin", "private")).tokenType());
    assertThrows(BusinessException.class, () -> authentication.token(new LoginCommand("missing", "private")));
    var probe = proxy();
    assertNotNull(probe.workspace("admin"));
    assertThrows(BusinessException.class, () -> probe.execute("admin", null));
  }

  @Test
  void accountInputIsBoundedAndControlCharactersAreRemoved() {
    assertEquals("adminforged", ObservationContext.account("admin\r\nforged"));
    assertEquals(64, ObservationContext.account("a".repeat(200)).length());
    assertNull(ObservationContext.account(null));
  }

  public static class Probe {
    @TrackBehavior(TrackBehavior.Event.RECORD_COMMAND)
    public List<Long> execute(String actor, List<RecordCommand> commands) {
      if (commands == null) throw new BusinessException("private failure message");
      return List.of(7L, 8L);
    }
    @TrackBehavior(TrackBehavior.Event.WORKSPACE_READ)
    public WorkspaceResponse workspace(String actor) {
      return new WorkspaceResponse(user(), List.of(), List.of(), List.of(), List.of(), List.of(), false, List.of());
    }
    @TrackBehavior(TrackBehavior.Event.ACADEMIC_BATCH)
    public int batch(String actor, BatchCommand command) { return 3; }
    private UserView user() { return new UserView("admin", "管理员", "A", "", true); }
  }
}
