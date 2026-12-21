package cn.yanzhou.api.controller;

import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.api.security.JwtTokenService;
import cn.yanzhou.application.command.*;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.application.dto.UserView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthenticationController {
  private final AccountUseCase accounts;
  private final SessionAccountResolver sessions;
  private final JwtTokenService tokens;

  public AuthenticationController(AccountUseCase accounts, SessionAccountResolver sessions, JwtTokenService tokens) {
    this.accounts = accounts;
    this.sessions = sessions;
    this.tokens = tokens;
  }

  @PostMapping("/login")
  public UserView login(HttpServletRequest request, @RequestBody LoginCommand command) {
    UserView user = accounts.login(command);
    request.getSession(true);
    request.changeSessionId();
    request.getSession().setAttribute("user", user.login());
    return user;
  }

  @PostMapping("/oauth2/token")
  public TokenResponse token(@RequestBody LoginCommand command) {
    UserView user = accounts.login(command);
    JwtTokenService.Token token = tokens.issue(user);
    return new TokenResponse(token.accessToken(), token.tokenType(), token.expiresIn(), user);
  }

  @PostMapping("/logout")
  public void logout(HttpSession session) {
    session.invalidate();
  }

  @PostMapping("/password")
  public void password(HttpServletRequest request, @RequestBody PasswordCommand command) {
    accounts.changePassword(sessions.require(request), command);
    HttpSession session = request.getSession(false);
    if (session != null) session.invalidate();
  }

  public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserView user) {}
}
