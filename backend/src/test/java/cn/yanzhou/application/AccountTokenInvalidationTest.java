package cn.yanzhou.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.application.command.PasswordCommand;
import cn.yanzhou.application.service.AccountService;
import cn.yanzhou.domain.model.Account;
import cn.yanzhou.domain.port.AccountRepository;
import cn.yanzhou.domain.port.PasswordHasher;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AccountTokenInvalidationTest {
  private final AccountRepository repository = mock(AccountRepository.class);
  private final PasswordHasher passwords = mock(PasswordHasher.class);
  private final AccountService service = new AccountService(repository, passwords);
  private final Account student = new Account("student01", "Student", "S", "", true);

  @Test
  void passwordChangeIncrementsAuthenticationVersion() {
    when(repository.passwordHash(student.login())).thenReturn(Optional.of("old-hash"));
    when(passwords.matches("old-pass-123", "old-hash")).thenReturn(true);
    when(passwords.hash("new-pass-456")).thenReturn("new-hash");
    when(repository.find(student.login())).thenReturn(Optional.of(student));

    service.changePassword(student.login(), new PasswordCommand("old-pass-123", "new-pass-456"));

    verify(repository).changePassword(student.login(), "new-hash");
    verify(repository).incrementTokenVersion(student.login());
  }
}
