package cn.yanzhou.application.service;

import static cn.yanzhou.domain.policy.Checks.*;

import cn.yanzhou.application.dto.BehaviorObservation;
import cn.yanzhou.application.dto.LoginObservation;
import cn.yanzhou.application.port.in.ObservationUseCase;
import cn.yanzhou.domain.model.BehaviorEvent;
import cn.yanzhou.domain.model.LoginLog;
import cn.yanzhou.domain.model.Account;
import cn.yanzhou.domain.port.AccountRepository;
import cn.yanzhou.domain.port.ObservationRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class ObservationService implements ObservationUseCase {
  private final ObservationRepository repository;
  private final AccountRepository accounts;

  public ObservationService(ObservationRepository repository, AccountRepository accounts) {
    this.repository = repository;
    this.accounts = accounts;
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void recordLogin(LoginObservation log) {
    repository.appendLogin(new LoginLog(0, log.userId(), log.username(), log.action(),
        log.loginType(), log.loginStatus(), log.failReason(), log.ip(), log.ipLocation(),
        log.userAgent(), log.deviceType(), log.deviceId(), log.os(), log.browser(),
        log.appVersion(), log.sessionId(), log.channel(), log.durationMs(), log.requestId(),
        log.occurredAt(), log.createdAt(), log.updatedAt()));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void recordBehavior(BehaviorObservation event) {
    repository.appendBehavior(new BehaviorEvent(0, event.actorLogin(), event.eventName(),
        event.succeeded(), event.errorCode(), event.durationMs(), event.requestId(),
        event.properties(), event.occurredAt()));
  }

  @Override
  @Transactional(readOnly = true)
  public List<LoginObservation> recentLogins(String actorLogin, int limit) {
    authorize(actorLogin, limit);
    return repository.recentLogins(limit).stream().map(log -> new LoginObservation(
        log.userId(), log.username(), log.action(), log.loginType(), log.loginStatus(),
        log.failReason(), log.ip(), log.ipLocation(), log.userAgent(), log.deviceType(),
        log.deviceId(), log.os(), log.browser(), log.appVersion(), log.sessionId(),
        log.channel(), log.durationMs(), log.requestId(), log.occurredAt(),
        log.createdAt(), log.updatedAt())).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<BehaviorObservation> recentBehaviors(String actorLogin, int limit) {
    authorize(actorLogin, limit);
    return repository.recentBehaviors(limit).stream().map(event -> new BehaviorObservation(
        event.actorLogin(), event.eventName(), event.succeeded(), event.errorCode(),
        event.durationMs(), event.requestId(), event.properties(), event.occurredAt())).toList();
  }

  private void authorize(String actorLogin, int limit) {
    permit(accounts.find(actorLogin).filter(Account::active).map(Account::admin).orElse(false));
    check(limit >= 1 && limit <= 200, "查询条数须在 1–200 之间");
  }
}
