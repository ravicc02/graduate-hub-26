package cn.yanzhou.api.security;

import cn.yanzhou.application.port.in.SessionUseCase;
import cn.yanzhou.domain.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

@Component
public class SessionAccountResolver {
  private final SessionUseCase accounts;
  private final JwtAccountResolver jwt;

  public SessionAccountResolver(SessionUseCase accounts, JwtAccountResolver jwt) {
    this.accounts = accounts;
    this.jwt = jwt;
  }

  public String require(HttpSession session) {
    if (session == null) throw new BusinessException(401, "请先登录");
    String login = (String) session.getAttribute("user");
    Object version = session.getAttribute("authVersion");
    if (!(version instanceof Number)
        || ((Number) version).longValue() != accounts.authenticationVersion(login)) {
      session.invalidate();
      throw new BusinessException(401, "登录已失效，请重新登录");
    }
    return login;
  }

  public String require(HttpServletRequest request) {
    String bearer = jwt.resolve(request);
    if (bearer != null) return bearer;
    return require(request.getSession(false));
  }

  public void revoke(HttpServletRequest request) {
    jwt.revoke(request);
  }
}
