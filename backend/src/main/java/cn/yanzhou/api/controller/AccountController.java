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
@RequestMapping("/api/users")
public class AccountController {
  private final AccountUseCase accounts;
  private final SessionAccountResolver sessions;

  public AccountController(AccountUseCase accounts, SessionAccountResolver sessions) {
    this.accounts = accounts;
    this.sessions = sessions;
  }

  @PostMapping
  public void manage(HttpServletRequest request, @RequestBody List<UserCommand> commands) {
    accounts.manage(sessions.require(request), commands);
  }
}
