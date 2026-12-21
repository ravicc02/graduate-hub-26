package cn.yanzhou.infrastructure.persistence;

import static cn.yanzhou.domain.policy.Checks.*;

import cn.yanzhou.domain.model.*;
import cn.yanzhou.domain.port.*;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAccountRepository implements AccountRepository {
  private final JdbcTemplate jdbc;
  private final RowMapper<Account> mapper =
      (row, index) ->
          new Account(
              row.getString("login"),
              row.getString("display_name"),
              row.getString("role"),
              row.getString("department"),
              row.getBoolean("active"));

  public JdbcAccountRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public List<Account> users() {
    return jdbc.query(
        "SELECT login,display_name,role,department,active FROM accounts ORDER BY login", mapper);
  }

  public Optional<Account> find(String login) {
    return jdbc
        .query(
            "SELECT login,display_name,role,department,active FROM accounts WHERE login=?",
            mapper,
            login)
        .stream()
        .findFirst();
  }

  public Optional<String> passwordHash(String login) {
    return jdbc
        .queryForList("SELECT passhash FROM accounts WHERE login=?", String.class, login)
        .stream()
        .findFirst();
  }

  public long tokenVersion(String login) {
    return jdbc.queryForObject(
        "SELECT token_version FROM accounts WHERE login=?", Long.class, login);
  }

  public void lockAuthentication(String login) {
    jdbc.queryForList("SELECT login FROM accounts WHERE login=? FOR UPDATE", String.class, login);
  }

  public void incrementTokenVersion(String login) {
    check(
        jdbc.update("UPDATE accounts SET token_version=token_version+1 WHERE login=?", login) == 1,
        "账号不存在");
  }

  public void insert(Account account, String passwordHash) {
    jdbc.update(
        "INSERT INTO accounts(login,display_name,role,department,passhash) VALUES(?,?,?,?,?)",
        account.login(),
        account.name(),
        account.role(),
        account.department(),
        passwordHash);
  }

  public void changePassword(String login, String passwordHash) {
    jdbc.update("UPDATE accounts SET passhash=? WHERE login=?", passwordHash, login);
  }

  public void setActive(String login, boolean active) {
    check(
        jdbc.update(
                "UPDATE accounts SET active=?,token_version=token_version+1 WHERE login=?",
                active,
                login)
            == 1,
        "账号不存在");
  }
}
