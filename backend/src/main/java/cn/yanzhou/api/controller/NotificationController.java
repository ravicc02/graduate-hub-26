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
@RequestMapping("/api/read")
public class NotificationController {
  private final NotificationUseCase notifications;
  private final SessionAccountResolver sessions;

  public NotificationController(
      NotificationUseCase notifications, SessionAccountResolver sessions) {
    this.notifications = notifications;
    this.sessions = sessions;
  }

  @PostMapping
  public void read(HttpServletRequest request, @RequestBody ReadMessageCommand command) {
    notifications.markRead(sessions.require(request), command);
  }
}
