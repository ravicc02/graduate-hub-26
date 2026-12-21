package cn.yanzhou.api.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.application.port.in.SessionUseCase;
import cn.yanzhou.application.port.in.TokenRevocationUseCase;
import cn.yanzhou.domain.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

class JwtAccountResolverTest {
  private final TokenRevocationUseCase revocations = mock(TokenRevocationUseCase.class);
  private final JwtTokenService tokens =
      new JwtTokenService("unit-test-jwt-secret-that-is-longer-than-32-bytes", 3600, revocations);
  private final SessionUseCase accounts = mock(SessionUseCase.class);
  private final JwtAccountResolver resolver = new JwtAccountResolver(accounts, tokens);
  private final HttpServletRequest request = mock(HttpServletRequest.class);

  @Test
  void acceptsTokenWhenAccountAuthenticationVersionMatches() {
    when(accounts.loginName("student")).thenReturn("student");
    when(accounts.authenticationVersion("student")).thenReturn(4L);
    when(request.getHeader("Authorization"))
        .thenReturn("Bearer " + tokens.issue(user(), 4).accessToken());

    assertEquals("student", resolver.resolve(request));
  }

  @Test
  void rejectsRevokedTokenAfterAuthenticationVersionChanges() {
    when(accounts.loginName("student")).thenReturn("student");
    when(accounts.authenticationVersion("student")).thenReturn(5L);
    when(request.getHeader("Authorization"))
        .thenReturn("Bearer " + tokens.issue(user(), 4).accessToken());

    BusinessException error =
        assertThrows(BusinessException.class, () -> resolver.resolve(request));
    assertEquals(401, error.status());
  }

  @Test
  void logoutRevokesOnlyThePresentedToken() {
    when(accounts.loginName("student")).thenReturn("student");
    when(accounts.authenticationVersion("student")).thenReturn(4L);
    var first = tokens.issue(user(), 4);
    var second = tokens.issue(user(), 4);
    when(request.getHeader("Authorization")).thenReturn("Bearer " + first.accessToken());

    resolver.revoke(request);
    var revokedId = org.mockito.ArgumentCaptor.forClass(String.class);
    verify(revocations).revoke(revokedId.capture(), any(java.time.Instant.class));
    when(revocations.isRevoked(revokedId.getValue())).thenReturn(true);
    when(request.getHeader("Authorization")).thenReturn("Bearer " + first.accessToken());
    assertEquals(
        401, assertThrows(BusinessException.class, () -> resolver.resolve(request)).status());
    when(request.getHeader("Authorization")).thenReturn("Bearer " + second.accessToken());
    assertEquals("student", resolver.resolve(request));
    verify(revocations, atLeastOnce()).isRevoked(revokedId.getValue());
  }

  private static UserView user() {
    return new cn.yanzhou.application.dto.UserView("student", "Student", "S", "", true);
  }
}
