package cn.yanzhou.api.controller;

import cn.yanzhou.api.security.JwtTokenService;
import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.application.command.*;
import cn.yanzhou.application.dto.LoginResult;
import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.application.observation.TrackLogin;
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

  public AuthenticationController(
      AccountUseCase accounts, SessionAccountResolver sessions, JwtTokenService tokens) {
    this.accounts = accounts;
    this.sessions = sessions;
    this.tokens = tokens;
  }

  @PostMapping("/login")
  @TrackLogin(channel = TrackLogin.Channel.SESSION)
  public UserView login(HttpServletRequest request, @RequestBody LoginCommand command) {
    LoginResult authenticated = accounts.login(command);
    request.getSession(true);
    request.changeSessionId();
    request.getSession().setAttribute("user", authenticated.user().login());
    request.getSession().setAttribute("authVersion", authenticated.authenticationVersion());
    return authenticated.user();
  }

  @PostMapping("/oauth2/token")
  @TrackLogin(channel = TrackLogin.Channel.JWT)
  public TokenResponse token(@RequestBody LoginCommand command) {
    LoginResult authenticated = accounts.login(command);
    JwtTokenService.Token token =
        tokens.issue(authenticated.user(), authenticated.authenticationVersion());
    return new TokenResponse(
        token.accessToken(), token.tokenType(), token.expiresIn(), authenticated.user());
  }

  @PostMapping("/logout")
  @TrackLogin(channel = TrackLogin.Channel.SESSION, action = TrackLogin.Action.LOGOUT)
  public void logout(HttpServletRequest request) {
    sessions.revoke(request);
    HttpSession session = request.getSession(false);
    if (session != null) session.invalidate();
  }

  @PostMapping("/password")
  public void password(HttpServletRequest request, @RequestBody PasswordCommand command) {
    accounts.changePassword(sessions.require(request), command);
    HttpSession session = request.getSession(false);
    if (session != null) session.invalidate();
  }

  public record TokenResponse(
      String accessToken, String tokenType, long expiresIn, UserView user) {}
}
