package cn.yanzhou.application.service;

import static cn.yanzhou.domain.policy.Checks.*;

import cn.yanzhou.application.command.BatchCommand;
import cn.yanzhou.application.port.in.AcademicBatchUseCase;
import cn.yanzhou.application.observation.TrackBehavior;
import cn.yanzhou.domain.model.*;
import cn.yanzhou.domain.policy.*;
import cn.yanzhou.domain.port.*;
import cn.yanzhou.domain.service.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class AcademicApplicationService implements AcademicBatchUseCase {
  private final RecordRepository records;
  private final AcademicService academic;
  private final AccountDirectory accounts;

  public AcademicApplicationService(RecordRepository records, AcademicService academic, AccountDirectory accounts) {
    this.records = records;
    this.academic = academic;
    this.accounts = accounts;
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  @TrackBehavior(TrackBehavior.Event.ACADEMIC_BATCH)
  public int execute(String actorLogin, BatchCommand command) {
    Account actor = accounts.account(actorLogin);
    permit(actor.admin());
    check(
        command != null
            && command.op() != null
            && Set.of("schedule", "archive", "snapshot", "sync", "number").contains(command.op()),
        "未知批量操作");
    records.lockWrites();
    BusinessRecord rule = command.rule() == null ? null : records.get(command.rule(), true);
    if (rule != null) check(rule.kind().equals("certRule") && rule.valid(), "请选择有效的证书规则");
    return academic.batch(
        command.op(), rule, command.ids() == null ? List.of() : command.ids(), actor.login());
  }
}
