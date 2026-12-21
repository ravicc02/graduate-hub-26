package cn.yanzhou.api.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.application.port.in.TokenRevocationUseCase;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class JwtTokenServiceTest {
  private final TokenRevocationUseCase revocations = mock(TokenRevocationUseCase.class);
  private final JwtTokenService tokens =
      new JwtTokenService("unit-test-jwt-secret-that-is-longer-than-32-bytes", 3600, revocations);

  @Test
  void issuesBearerTokenAndReadsSubjectAndAuthenticationVersion() {
    var token = tokens.issue(new UserView("student", "学生", "S", "学院", true), 7);

    assertEquals("Bearer", token.tokenType());
    assertEquals(3600, token.expiresIn());
    assertEquals("student", tokens.identity(token.accessToken()).subject());
    assertEquals(7, tokens.identity(token.accessToken()).authenticationVersion());
  }

  @Test
  void rejectsTamperedToken() {
    var token = tokens.issue(new UserView("student", "学生", "S", "学院", true), 0);
    String tampered = token.accessToken().substring(0, token.accessToken().length() - 2) + "xx";

    assertThrows(RuntimeException.class, () -> tokens.identity(tampered));
  }

  @Test
  void logoutRevokesOnlyThePresentedTokenId() {
    var first = tokens.issue(new UserView("student", "学生", "S", "学院", true), 4);
    tokens.revoke(first.accessToken());
    var second = tokens.issue(new UserView("student", "学生", "S", "学院", true), 4);

    verify(revocations).revoke(anyString(), any(Instant.class));
    assertEquals("student", tokens.identity(second.accessToken()).subject());
  }
}
