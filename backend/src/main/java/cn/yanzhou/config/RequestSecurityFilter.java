package cn.yanzhou.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RequestSecurityFilter extends OncePerRequestFilter {
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain next)
      throws ServletException, IOException {
    res.setHeader("X-Content-Type-Options", "nosniff");
    res.setHeader("X-Frame-Options", "DENY");
    res.setHeader("Referrer-Policy", "same-origin");
    if (req.getRequestURI().startsWith("/api/")) {
      res.setHeader("Cache-Control", "no-store");
      if (req.getRequestURI().equals("/api/oauth2/token")) {
        next.doFilter(req, res);
        return;
      }
      if (!req.getMethod().equals("GET") && !"1".equals(req.getHeader("X-Yanzhou"))) {
        res.sendError(403);
        return;
      }
    }
    next.doFilter(req, res);
  }
}
