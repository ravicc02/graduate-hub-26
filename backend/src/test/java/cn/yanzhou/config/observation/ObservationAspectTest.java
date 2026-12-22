package cn.yanzhou.config.observation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.api.controller.AuthenticationController.TokenResponse;
import cn.yanzhou.application.command.*;
import cn.yanzhou.application.dto.*;
import cn.yanzhou.application.observation.*;
import cn.yanzhou.application.port.in.ObservationUseCase;
import cn.yanzhou.domain.exception.BusinessException;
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

class ObservationAspectTest {
  private final ObservationUseCase observations = mock(ObservationUseCase.class);

  @AfterEach
  void clearRequest() { RequestContextHolder.resetRequestAttributes(); }

  private Probe proxy() throws Exception {
    var factory = new AspectJProxyFactory(new Probe());
    factory.addAspect(new LoginObservationAspect(observations));
    factory.addAspect(new BehaviorObservationAspect(observations,
        new JacksonDocumentCodec(new ObjectMapper()), new ResourceCatalogRepository()));
    return factory.getProxy();
  }

  @Test
  void jwtAndSessionLoginUseTheSameRequestIdWithoutStoringSecrets() throws Exception {
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    var probe = proxy();
    probe.token(new LoginCommand("admin", "sensitive-password"));
    probe.session(new LoginCommand("admin", "sensitive-password"));
    var capture = ArgumentCaptor.forClass(LoginObservation.class);
    verify(observations, times(2)).recordLogin(capture.capture());
    var jwt = capture.getAllValues().get(0);
    var session = capture.getAllValues().get(1);
    assertTrue(jwt.succeeded());
    assertEquals("admin", jwt.actorLogin());
    assertEquals("JWT", jwt.channel());
    assertEquals("SESSION", session.channel());
    assertEquals(jwt.requestId(), session.requestId());
    assertDoesNotThrow(() -> UUID.fromString(jwt.requestId()));
    assertTrue(jwt.durationMs() >= 0);
    assertFalse(jwt.toString().contains("sensitive-password"));
    assertFalse(jwt.toString().contains("secret-access-token"));
  }

  @Test
  void failedLoginIsLoggedAndRethrowsTheOriginalException() throws Exception {
    var probe = proxy();
    var failure = assertThrows(BusinessException.class, () -> probe.token(new LoginCommand("missing", "private")));
    assertEquals("private failure message", failure.getMessage());
    var capture = ArgumentCaptor.forClass(LoginObservation.class);
    verify(observations).recordLogin(capture.capture());
    var log = capture.getValue();
    assertEquals("missing", log.attemptedLogin());
    assertNull(log.actorLogin());
    assertFalse(log.succeeded());
    assertEquals("HTTP_400", log.errorCode());
    assertFalse(log.toString().contains("private"));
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
    var probe = proxy();
    assertEquals("Bearer", probe.token(new LoginCommand("admin", "private")).tokenType());
    assertThrows(BusinessException.class, () -> probe.token(new LoginCommand("missing", "private")));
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
    @TrackLogin(TrackLogin.Channel.JWT)
    public TokenResponse token(LoginCommand command) {
      if (!command.login().equals("admin")) throw new BusinessException("private failure message");
      return new TokenResponse("secret-access-token", "Bearer", 3600, user());
    }
    @TrackLogin(TrackLogin.Channel.SESSION)
    public UserView session(LoginCommand command) { return user(); }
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
