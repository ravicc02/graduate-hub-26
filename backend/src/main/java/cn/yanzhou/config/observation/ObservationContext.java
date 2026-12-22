package cn.yanzhou.config.observation;

import cn.yanzhou.domain.exception.BusinessException;
import java.util.UUID;
import java.util.Locale;
import org.slf4j.Logger;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

final class ObservationContext {
  private static final String REQUEST_ID = ObservationContext.class.getName() + ".requestId";

  private ObservationContext() {}

  static String requestId() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
      var request = attributes.getRequest();
      if (!(request.getAttribute(REQUEST_ID) instanceof String)) {
        request.setAttribute(REQUEST_ID, UUID.randomUUID().toString());
      }
      return (String) request.getAttribute(REQUEST_ID);
    }
    return UUID.randomUUID().toString();
  }

  static String account(String value) {
    if (value == null) return null;
    // Never serialize arguments. Limit and remove control characters from this explicit field.
    return value.codePoints().filter(c -> !Character.isISOControl(c)).limit(64)
        .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
  }

  static String bounded(String value, int maximum) {
    if (value == null) return null;
    return value.codePoints().filter(c -> !Character.isISOControl(c)).limit(maximum)
        .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
  }

  static jakarta.servlet.http.HttpServletRequest request() {
    return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
        ? attributes.getRequest() : null;
  }

  static ClientDetails clientDetails(String userAgent) {
    String normalized = userAgent == null ? "" : userAgent.toLowerCase(Locale.ROOT);
    String device = normalized.contains("ipad") || normalized.contains("tablet") ? "Tablet"
        : normalized.contains("mobile") || normalized.contains("iphone") || normalized.contains("android") ? "Mobile" : "PC";
    String browser = normalized.contains("edg/") ? "Edge" : normalized.contains("firefox/") ? "Firefox"
        : normalized.contains("chrome/") && !normalized.contains("chromium/") ? "Chrome"
        : normalized.contains("safari/") && !normalized.contains("chrome/") ? "Safari" : "Other";
    String os = normalized.contains("windows") ? "Windows" : normalized.contains("android") ? "Android"
        : normalized.contains("iphone") || normalized.contains("ipad") || normalized.contains("ios") ? "iOS"
        : normalized.contains("mac os") ? "macOS" : normalized.contains("linux") ? "Linux" : "Other";
    return new ClientDetails(device, os, browser);
  }

  record ClientDetails(String deviceType, String os, String browser) {}

  static String errorCode(Throwable failure) {
    if (failure == null) return null;
    return failure instanceof BusinessException business ? "HTTP_" + business.status() : "INTERNAL_ERROR";
  }

  static String failureReason(Throwable failure) {
    if (failure == null) return null;
    if (failure instanceof BusinessException business) return bounded(business.getMessage(), 512);
    return "系统暂时无法完成登录";
  }

  static long duration(long started) {
    return Math.max(0, (System.nanoTime() - started) / 1_000_000);
  }

  static void safely(Logger logger, Runnable write) {
    try {
      write.run();
    } catch (RuntimeException failure) {
      // Do not log exception messages/arguments: JDBC exceptions can contain bound values.
      logger.warn("Observation persistence failed: {}", failure.getClass().getSimpleName());
    }
  }
}
