package cn.yanzhou.api.controller;

import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.application.command.*;
import cn.yanzhou.application.dto.*;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.application.dto.UserView;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/workspace")
public class WorkspaceController {
  private final WorkspaceUseCase workspace;
  private final SessionAccountResolver sessions;

  public WorkspaceController(WorkspaceUseCase workspace, SessionAccountResolver sessions) {
    this.workspace = workspace;
    this.sessions = sessions;
  }

  @GetMapping
  public WorkspaceResponse get(HttpServletRequest request) {
    return workspace.load(sessions.require(request));
  }
}
