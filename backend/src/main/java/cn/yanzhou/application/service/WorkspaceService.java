package cn.yanzhou.application.service;

import static cn.yanzhou.domain.policy.Checks.*;

import cn.yanzhou.application.dto.*;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.application.observation.TrackBehavior;
import cn.yanzhou.domain.model.*;
import cn.yanzhou.domain.port.NotificationRepository;
import cn.yanzhou.domain.policy.*;
import cn.yanzhou.domain.port.*;
import cn.yanzhou.domain.service.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class WorkspaceService implements WorkspaceUseCase {
  private final RecordRepository records;
  private final AccountDirectory accounts;
  private final CatalogRepository catalog;
  private final PermissionService permissions;
  private final AcademicService academic;
  private final NotificationRepository notifications;
  private final ExchangeGateway gateway;

  public WorkspaceService(
      RecordRepository records,
      AccountDirectory accounts,
      CatalogRepository catalog,
      PermissionService permissions,
      AcademicService academic,
      NotificationRepository notifications,
      ExchangeGateway gateway) {
    this.records = records;
    this.accounts = accounts;
    this.catalog = catalog;
    this.permissions = permissions;
    this.academic = academic;
    this.notifications = notifications;
    this.gateway = gateway;
  }

  @Transactional(readOnly = true)
  @TrackBehavior(TrackBehavior.Event.WORKSPACE_READ)
  public WorkspaceResponse load(String actorLogin) {
    Account actor = accounts.account(actorLogin);
    RecordAccess access = permissions.forAccount(actor);
    List<BusinessRecord> visible = records.all().stream().filter(access::see).toList();
    Set<String> kinds =
        visible.stream().map(BusinessRecord::kind).collect(java.util.stream.Collectors.toSet());
    List<ModuleView> modules =
        catalog.modules().stream()
            .filter(module -> access.available(module) || kinds.contains(module.key()))
            .map(
                module ->
                    new ModuleView(
                        module.key(),
                        module.name(),
                        module.group(),
                        access.fields(module).stream()
                            .filter(field -> !access.hidden(module.key(), field.name(), false))
                            .map(
                                field ->
                                    new FieldView(
                                        field.name(),
                                        field.type(),
                                        field.required(),
                                        access.hidden(module.key(), field.name(), true)))
                            .toList(),
                        access.create(module),
                        access.manages(module.key()),
                        module.flow()))
            .toList();
    List<RecordView> views =
        visible.stream()
            .map(
                record ->
                    new RecordView(
                        record.id(),
                        record.kind(),
                        record.owner(),
                        access.visible(record),
                        record.version(),
                        record.state(),
                        record.stage(),
                        record.steps(),
                        access.config("route", record.kind()).stream()
                            .filter(rule -> RecordValues.inRange(rule, record.data()))
                            .map(rule -> rule.val("不通过类型"))
                            .findFirst()
                            .orElse(""),
                        record.updated(),
                        record.created(),
                        access.edit(record),
                        access.review(record),
                        access.submitter(record),
                        access.canWithdraw(record)))
            .toList();
    List<Account> users =
        access.users().values().stream()
            .filter(
                user ->
                    actor.admin()
                        || user.active()
                            && (user.is("TA")
                                || user.login().equals(actor.login())
                                || visible.stream()
                                    .anyMatch(
                                        record ->
                                            record.owner().equals(user.login())
                                                || record.steps().contains("@" + user.login()))))
            .sorted(Comparator.comparing(Account::login))
            .toList();
    List<String> clearance =
        records.records("clearRule").stream()
            .sorted(Comparator.comparingDouble(rule -> RecordValues.num(rule.val("顺序"))))
            .map(rule -> rule.val("部门"))
            .toList();
    return new WorkspaceResponse(
        userView(actor),
        modules,
        views,
        users.stream().map(this::userView).toList(),
        messages(actor.login()),
        academic.evaluations(actor),
        gateway.configured(),
        clearance);
  }

  public List<NotificationView> messages(String actorLogin) {
    return notifications.messages(accounts.account(actorLogin).login()).stream()
        .map(this::notificationView)
        .toList();
  }

  private UserView userView(Account account) {
    return new UserView(
        account.login(), account.name(), account.role(), account.department(), account.active());
  }

  private NotificationView notificationView(Notification notification) {
    return new NotificationView(
        notification.id(), notification.rid(), notification.title(), notification.seen(), notification.created());
  }
}
