package cn.yanzhou.api.controller;

import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.application.command.*;
import cn.yanzhou.application.dto.*;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.application.dto.UserView;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ExchangeController {
  private final ExchangeUseCase exchange;
  private final SessionAccountResolver sessions;

  public ExchangeController(ExchangeUseCase exchange, SessionAccountResolver sessions) {
    this.exchange = exchange;
    this.sessions = sessions;
  }

  @GetMapping("/exchange/{kind}")
  public ExchangeResponse export(
      HttpServletRequest request,
      @PathVariable String kind,
      @RequestParam(defaultValue = "0") long after,
      @RequestParam(defaultValue = "200") int limit) {
    return exchange.export(sessions.require(request), kind, after, limit);
  }

  @PostMapping("/deliver/{id}")
  public void deliver(HttpServletRequest request, @PathVariable long id) {
    exchange.deliver(sessions.require(request), id);
  }
}
