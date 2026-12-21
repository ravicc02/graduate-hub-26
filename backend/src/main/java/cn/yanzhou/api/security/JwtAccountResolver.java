package cn.yanzhou.api.security;

import cn.yanzhou.application.port.in.SessionUseCase;
import cn.yanzhou.domain.exception.BusinessException;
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
    if (header == null || !header.startsWith("Bearer ")) return null;
    String token = header.substring(7).trim();
    if (token.isEmpty()) throw new BusinessException(401, "Bearer Token 不能为空");
    try {
      return accounts.loginName(tokens.subject(token));
    } catch (BusinessException error) {
      throw error;
    } catch (RuntimeException error) {
      throw new BusinessException(401, "Bearer Token 无效或已过期");
    }
  }
}
