package cn.yanzhou.api.security;

import static org.junit.jupiter.api.Assertions.*;

import cn.yanzhou.application.dto.UserView;
import org.junit.jupiter.api.Test;

class JwtTokenServiceTest {
  private final JwtTokenService tokens =
      new JwtTokenService(
          "unit-test-jwt-secret-that-is-longer-than-32-bytes", 3600);

  @Test
  void issuesBearerTokenAndReadsSubject() {
    var token = tokens.issue(new UserView("student", "学生", "S", "学院", true));

    assertEquals("Bearer", token.tokenType());
    assertEquals(3600, token.expiresIn());
    assertEquals("student", tokens.subject(token.accessToken()));
  }

  @Test
  void rejectsTamperedToken() {
    var token = tokens.issue(new UserView("student", "学生", "S", "学院", true));
    String tampered = token.accessToken().substring(0, token.accessToken().length() - 2) + "xx";

    assertThrows(RuntimeException.class, () -> tokens.subject(tampered));
  }
}
