package cn.yanzhou.application.service;

import static cn.yanzhou.domain.policy.Checks.*;

import cn.yanzhou.application.command.RecordCommand;
import cn.yanzhou.application.dto.AuditView;
import cn.yanzhou.application.port.in.RecordCommandUseCase;
import cn.yanzhou.application.observation.TrackBehavior;
import cn.yanzhou.domain.exception.BusinessException;
import cn.yanzhou.domain.model.*;
import cn.yanzhou.domain.policy.*;
import cn.yanzhou.domain.port.*;
import cn.yanzhou.domain.service.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class RecordCommandService implements RecordCommandUseCase {
  private final RecordRepository records;
  private final PermissionService permissions;
  private final WorkflowService workflows;
  private final AuditRepository audit;
  private final AccountDirectory accounts;

  public RecordCommandService(
      RecordRepository records,
      PermissionService permissions,
      WorkflowService workflows,
      AuditRepository audit,
      AccountDirectory accounts) {
    this.records = records;
    this.permissions = permissions;
    this.workflows = workflows;
    this.audit = audit;
    this.accounts = accounts;
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  @TrackBehavior(TrackBehavior.Event.RECORD_COMMAND)
  public List<Long> execute(String actorLogin, List<RecordCommand> commands) {
    Account actor = accounts.account(actorLogin);
    check(commands != null && !commands.isEmpty() && commands.size() <= 1000, "每次可处理 1–1000 条记录");
    records.lockWrites();
    List<Long> ids = new ArrayList<>();
    for (int index = 0; index < commands.size(); index++) {
      RecordCommand command = commands.get(index);
      try {
        check(command != null && command.op() != null, "操作不能为空");
        BusinessRecord record = command.id() == null ? null : records.get(command.id(), true);
        if (record != null)
          check(
              record.version() == command.version()
                  && (command.op().equals("restore") || !record.removed()),
              "记录已变化，请刷新后重试");
        RecordAccess access = permissions.forAccount(actor);
        if (command.op().equals("save")) {
          check(
              command.kind() != null
                  && command.data() != null
                  && !command.kind().equals("snapshot"),
              "请指定业务和表单数据，快照请使用生成功能");
          ids.add(workflows.save(access, command.kind(), command.data(), record));
        } else {
          check(record != null, "请选择记录");
          workflows.act(access, record, command.op(), Objects.toString(command.note(), ""));
          ids.add(record.id());
        }
      } catch (BusinessException error) {
        if (commands.size() == 1) throw error;
        throw new BusinessException(
            error.status(), "第 " + (index + 1) + " 条：" + error.getMessage() + "，本批未保存");
      }
    }
    return ids;
  }

  @Transactional(readOnly = true)
  public List<AuditView> history(String actorLogin, long id) {
    Account actor = accounts.account(actorLogin);
    var record = records.get(id, false);
    permit(permissions.forAccount(actor).see(record));
    return audit.history(id).stream()
        .map(event -> new AuditView(event.actor(), event.action(), event.note(), event.happened()))
        .toList();
  }
}
