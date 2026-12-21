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
@RequestMapping("/api")
public class RecordController {
  private final RecordCommandUseCase commands;
  private final AcademicBatchUseCase academic;
  private final SessionAccountResolver sessions;

  public RecordController(
      RecordCommandUseCase commands,
      AcademicBatchUseCase academic,
      SessionAccountResolver sessions) {
    this.commands = commands;
    this.academic = academic;
    this.sessions = sessions;
  }

  @PostMapping("/records")
  public List<Long> change(HttpServletRequest request, @RequestBody List<RecordCommand> body) {
    return commands.execute(sessions.require(request), body);
  }

  @PostMapping("/batch")
  public int batch(HttpServletRequest request, @RequestBody BatchCommand command) {
    return academic.execute(sessions.require(request), command);
  }

  @GetMapping("/history/{id}")
  public List<AuditView> history(HttpServletRequest request, @PathVariable long id) {
    return commands.history(sessions.require(request), id);
  }
}
