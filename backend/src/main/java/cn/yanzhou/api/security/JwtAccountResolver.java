package cn.yanzhou.api.security;

import cn.yanzhou.application.port.in.SessionUseCase;
import cn.yanzhou.domain.exception.BusinessException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class JwtAccountResolver {
  private final SessionUseCase accounts;
  private final JwtTokenService tokens;

  public JwtAccountResolver(SessionUseCase accounts, JwtTokenService tokens) {
    this.accounts = accounts;
    this.tokens = tokens;
  }

  public String resolve(HttpServletRequest request) {
    String header = request.getHeader("Authorization");
    if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
    String token = header.substring(7).trim();
    if (token.isEmpty()) throw new BusinessException(401, "Bearer Token 不能为空");
    try {
      JwtTokenService.Identity identity = tokens.identity(token);
      String subject = identity.subject();
      if (identity.authenticationVersion() != accounts.authenticationVersion(subject))
        throw new BusinessException(401, "Bearer Token 已撤销，请重新登录");
      return subject;
    } catch (BusinessException error) {
      throw error;
    } catch (JwtException | IllegalArgumentException error) {
      throw new BusinessException(401, "Bearer Token 无效或已过期");
    }
  }

  public void revoke(HttpServletRequest request) {
    String header = request.getHeader("Authorization");
    if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) return;
    try {
      tokens.revoke(header.substring(7).trim());
    } catch (JwtException | IllegalArgumentException error) {
      // Invalid credentials already grant no access. Logout remains idempotent.
    }
  }
}
