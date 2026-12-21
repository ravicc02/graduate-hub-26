package cn.yanzhou.application.service;

import static cn.yanzhou.domain.policy.Checks.*;

import cn.yanzhou.application.command.*;
import cn.yanzhou.application.dto.LoginResult;
import cn.yanzhou.application.dto.UserView;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.domain.exception.BusinessException;
import cn.yanzhou.domain.model.*;
import cn.yanzhou.domain.policy.*;
import cn.yanzhou.domain.port.*;
import cn.yanzhou.domain.service.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class AccountService implements AccountUseCase {
  private final AccountRepository repository;
  private final PasswordHasher passwords;

  public AccountService(AccountRepository repository, PasswordHasher passwords) {
    this.repository = repository;
    this.passwords = passwords;
  }

  public String loginName(String login) {
    if (login == null) throw new BusinessException(401, "请先登录");
    return repository
        .find(login)
        .filter(Account::active)
        .map(Account::login)
        .orElseThrow(() -> new BusinessException(401, "账号已停用，请联系管理员"));
  }

  public long authenticationVersion(String login) {
    loginName(login);
    return repository.tokenVersion(login);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public LoginResult login(LoginCommand command) {
    check(command != null && command.login() != null && command.password() != null, "请输入账号和密码");
    repository.lockAuthentication(command.login());
    var user = repository.find(command.login());
    check(
        user.isPresent()
            && user.get().active()
            && passwords.matches(
                command.password(), repository.passwordHash(command.login()).orElse(null)),
        "账号或密码错误，或账号已停用");
    Account account = user.get();
    return new LoginResult(
        new UserView(
            account.login(),
            account.name(),
            account.role(),
            account.department(),
            account.active()),
        repository.tokenVersion(account.login()));
  }

  @Transactional
  public void changePassword(String actorLogin, PasswordCommand command) {
    check(command != null, "请输入原密码和新密码");
    validatePassword(command.password());
    repository.lockAuthentication(actorLogin);
    loginName(actorLogin);
    check(
        passwords.matches(command.old(), repository.passwordHash(actorLogin).orElse(null)),
        "原密码不正确");
    repository.changePassword(actorLogin, passwords.hash(command.password()));
    repository.incrementTokenVersion(actorLogin);
  }

  @Transactional
  public void manage(String actorLogin, List<UserCommand> commands) {
    permit(repository.find(actorLogin).filter(Account::active).map(Account::admin).orElse(false));
    check(commands != null && !commands.isEmpty() && commands.size() <= 1000, "每批可处理 1–1000 个账号");
    for (UserCommand command : commands) {
      if (command.active() != null) {
        permit(!Objects.equals(command.login(), actorLogin));
        repository.setActive(command.login(), command.active());
      } else
        create(
            command.login(),
            command.name(),
            command.role(),
            Objects.toString(command.department(), ""),
            command.password());
    }
  }

  public void createInitialAdministrator(
      String login, String name, String department, String password) {
    create(login, name, "A", department, password);
  }

  public void create(String login, String name, String role, String department, String password) {
    check(login != null && role != null && name != null, "账号信息格式不正确");
    check(
        login.matches("[a-zA-Z0-9_.-]{2,60}")
            && !name.isBlank()
            && name.length() <= 64
            && Set.of("A", "P", "S", "C", "T").contains(role)
            && department.length() <= 100,
        "请核对账号、姓名、角色和部门");
    validatePassword(password);
    repository.insert(new Account(login, name, role, department, true), passwords.hash(password));
  }

  private void validatePassword(String password) {
    check(
        password != null
            && password.length() >= 8
            && password.getBytes(StandardCharsets.UTF_8).length <= 72,
        "密码至少 8 位且不超过 72 字节");
  }
}
