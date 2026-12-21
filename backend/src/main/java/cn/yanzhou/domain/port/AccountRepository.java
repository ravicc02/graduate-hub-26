package cn.yanzhou.domain.port;

import cn.yanzhou.domain.model.*;
import java.util.*;

public interface AccountRepository {
  List<Account> users();

  Optional<Account> find(String login);

  Optional<String> passwordHash(String login);

  void lockAuthentication(String login);

  long tokenVersion(String login);

  void incrementTokenVersion(String login);

  void insert(Account account, String passwordHash);

  void changePassword(String login, String passwordHash);

  void setActive(String login, boolean active);
}
