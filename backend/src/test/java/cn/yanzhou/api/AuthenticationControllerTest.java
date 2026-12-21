package cn.yanzhou.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.api.controller.AuthenticationController;
import cn.yanzhou.api.security.JwtAccountResolver;
import cn.yanzhou.api.security.JwtTokenService;
import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.application.command.LoginCommand;
import cn.yanzhou.application.dto.LoginResult;
import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.application.port.in.AccountUseCase;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

class AuthenticationControllerTest {
  private final AccountUseCase accounts = mock(AccountUseCase.class);
  private final SessionAccountResolver sessions = mock(SessionAccountResolver.class);

  @Test
  void logoutRevokesBearerAndRevokeDoesNotInvalidateAnotherTokenFromSameAccount() {
    var revoked = new java.util.HashSet<String>();
    var revocations =
        new cn.yanzhou.application.port.in.TokenRevocationUseCase() {
          public void revoke(String tokenId, java.time.Instant expiresAt) {
            revoked.add(tokenId);
          }

          public boolean isRevoked(String tokenId) {
            return revoked.contains(tokenId);
          }
        };
    var tokens =
        new JwtTokenService(
            "integration-test-jwt-secret-at-least-32-bytes-long", 3600, revocations);
    var identity = new UserView("admin", "Admin", "A", "", true);
    var first = tokens.issue(identity, 3);
    var second = tokens.issue(identity, 3);
    var resolver = new JwtAccountResolver(accounts, tokens);
    var request = mock(HttpServletRequest.class);
    when(request.getHeader("Authorization")).thenReturn("Bearer " + first.accessToken());
    when(accounts.loginName("admin")).thenReturn("admin");
    when(accounts.authenticationVersion("admin")).thenReturn(3L);
    var sessionResolver = mock(SessionAccountResolver.class);
    doAnswer(
            invocation -> {
              resolver.revoke(request);
              return null;
            })
        .when(sessionResolver)
        .revoke(request);
    when(request.getSession(false)).thenReturn(null);
    var controller = new AuthenticationController(accounts, sessionResolver, tokens);

    controller.logout(request);

    assertEquals(
        401,
        assertThrows(
                cn.yanzhou.domain.exception.BusinessException.class,
                () -> resolver.resolve(request))
            .status());
    when(request.getHeader("Authorization")).thenReturn("Bearer " + second.accessToken());
    assertEquals("admin", resolver.resolve(request));
  }

  @Test
  void tokenEndpointIssuesBearerTokenWithCurrentAccountVersion() {
    var revocations = mock(cn.yanzhou.application.port.in.TokenRevocationUseCase.class);
    var tokens =
        new JwtTokenService(
            "integration-test-jwt-secret-at-least-32-bytes-long", 3600, revocations);
    when(accounts.login(new LoginCommand("admin", "password123")))
        .thenReturn(new LoginResult(new UserView("admin", "Admin", "A", "", true), 9));
    when(accounts.authenticationVersion("admin")).thenReturn(9L);
    var controller = new AuthenticationController(accounts, sessions, tokens);

    var response = controller.token(new LoginCommand("admin", "password123"));

    assertEquals("Bearer", response.tokenType());
    assertEquals("admin", tokens.identity(response.accessToken()).subject());
    assertEquals(9, tokens.identity(response.accessToken()).authenticationVersion());
  }
}
