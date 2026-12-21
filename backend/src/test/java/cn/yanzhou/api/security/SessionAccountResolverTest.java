package cn.yanzhou.api.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.application.port.in.SessionUseCase;
import cn.yanzhou.domain.exception.BusinessException;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

class SessionAccountResolverTest {
  @Test
  void passwordVersionChangeInvalidatesOtherCookieSessions() {
    SessionUseCase accounts = mock(SessionUseCase.class);
    HttpSession session = mock(HttpSession.class);
    when(session.getAttribute("user")).thenReturn("student");
    when(session.getAttribute("authVersion")).thenReturn(2L);
    when(accounts.authenticationVersion("student")).thenReturn(3L);
    var resolver = new SessionAccountResolver(accounts, mock(JwtAccountResolver.class));
    assertEquals(
        401, assertThrows(BusinessException.class, () -> resolver.require(session)).status());
    verify(session).invalidate();
  }

  @Test
  void olderSessionsWithoutVersionRequireLogin() {
    var session = mock(HttpSession.class);
    var resolver =
        new SessionAccountResolver(mock(SessionUseCase.class), mock(JwtAccountResolver.class));
    assertEquals(
        401, assertThrows(BusinessException.class, () -> resolver.require(session)).status());
    verify(session).invalidate();
  }
}
