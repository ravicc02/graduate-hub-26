package cn.yanzhou.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yanzhou.application.dto.*;
import cn.yanzhou.application.service.ObservationService;
import cn.yanzhou.domain.exception.BusinessException;
import cn.yanzhou.domain.model.Account;
import cn.yanzhou.domain.port.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.*;

class ObservationServiceTest {
  private final ObservationRepository repository = mock(ObservationRepository.class);
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final ObservationService service = new ObservationService(repository, accounts);

  @Test
  void onlyActiveAdministratorsCanReadBoundedObservationQueries() {
    when(accounts.find("student")).thenReturn(Optional.of(new Account("student", "学生", "S", "", true)));
    when(accounts.find("admin")).thenReturn(Optional.of(new Account("admin", "管理员", "A", "", true)));
    when(accounts.find("disabled")).thenReturn(Optional.of(new Account("disabled", "管理员", "A", "", false)));
    assertEquals(403, assertThrows(BusinessException.class, () -> service.recentLogins("student", 50)).status());
    assertEquals(403, assertThrows(BusinessException.class, () -> service.recentBehaviors("disabled", 50)).status());
    assertThrows(BusinessException.class, () -> service.recentLogins("admin", 201));
    assertThrows(BusinessException.class, () -> service.recentBehaviors("admin", 0));
    service.recentLogins("admin", 200);
    service.recentBehaviors("admin", 1);
    verify(repository).recentLogins(200);
    verify(repository).recentBehaviors(1);
    verifyNoMoreInteractions(repository);
  }

  @Test
  void writesMapToDomainRecordsAndRequireIndependentTransactions() throws Exception {
    var now = Instant.now();
    service.recordLogin(new LoginObservation("admin", "admin", "login", 1, true, null,
        "127.0.0.1", null, "test", "PC", null, "Windows", "Chrome", null, "token-id",
        "JWT", 2, UUID.randomUUID().toString(), now, now, now));
    service.recordBehavior(new BehaviorObservation("admin", "WORKSPACE_READ", true, null, 1, UUID.randomUUID().toString(), "{}", now));
    verify(repository).appendLogin(argThat(log -> log.loginStatus() && log.ip().equals("127.0.0.1") && log.occurredAt().equals(now)));
    verify(repository).appendBehavior(argThat(event -> event.properties().equals("{}")));
    for (var method : ObservationService.class.getDeclaredMethods()) {
      if (method.getName().startsWith("record")) {
        assertEquals(Propagation.REQUIRES_NEW, method.getAnnotation(Transactional.class).propagation());
      }
    }
  }
}
