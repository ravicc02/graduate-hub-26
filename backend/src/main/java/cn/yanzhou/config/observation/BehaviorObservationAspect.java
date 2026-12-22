package cn.yanzhou.config.observation;

import cn.yanzhou.application.command.BatchCommand;
import cn.yanzhou.application.command.RecordCommand;
import cn.yanzhou.application.dto.BehaviorObservation;
import cn.yanzhou.application.dto.WorkspaceResponse;
import cn.yanzhou.application.observation.TrackBehavior;
import cn.yanzhou.application.port.in.ObservationUseCase;
import cn.yanzhou.domain.port.CatalogRepository;
import cn.yanzhou.domain.port.DocumentCodec;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
// Outside the transaction advisor: success means commit succeeded, failure includes rollback.
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class BehaviorObservationAspect {
  private static final Logger LOG = LoggerFactory.getLogger(BehaviorObservationAspect.class);
  private static final Set<String> OPERATIONS = Set.of("save", "approve", "reject", "withdraw",
      "delete", "restore", "submit", "issue");
  private static final Set<String> BATCHES = Set.of("schedule", "archive", "snapshot", "sync", "number");
  private final ObservationUseCase observations;
  private final DocumentCodec codec;
  private final Set<String> kinds;

  public BehaviorObservationAspect(ObservationUseCase observations, DocumentCodec codec, CatalogRepository catalog) {
    this.observations = observations;
    this.codec = codec;
    this.kinds = catalog.modules().stream().map(module -> module.key()).collect(Collectors.toUnmodifiableSet());
  }

  @Around("@annotation(tracking)")
  public Object observe(ProceedingJoinPoint point, TrackBehavior tracking) throws Throwable {
    Instant occurredAt = Instant.now();
    long started = System.nanoTime();
    Object result = null;
    Throwable failure = null;
    try {
      result = point.proceed();
      return result;
    } catch (Throwable error) {
      failure = error;
      throw error;
    } finally {
      Object completed = result;
      Throwable outcome = failure;
      ObservationContext.safely(LOG, () -> {
        Object[] args = point.getArgs();
        String actor = args.length > 0 && args[0] instanceof String login ? ObservationContext.account(login) : null;
        observations.recordBehavior(new BehaviorObservation(actor, tracking.value().name(), outcome == null,
            ObservationContext.errorCode(outcome), ObservationContext.duration(started),
            ObservationContext.requestId(), codec.write(properties(tracking.value(), args, completed)), occurredAt));
      });
    }
  }

  private Map<String, Object> properties(TrackBehavior.Event event, Object[] args, Object result) {
    Map<String, Object> values = new LinkedHashMap<>();
    if (event == TrackBehavior.Event.WORKSPACE_READ && result instanceof WorkspaceResponse workspace) {
      values.put("moduleCount", workspace.modules().size());
      values.put("visibleRecordCount", workspace.rows().size());
    } else if (event == TrackBehavior.Event.RECORD_COMMAND && args.length > 1 && args[1] instanceof List<?> commands) {
      values.put("commandCount", commands.size());
      Map<String, Integer> operations = new TreeMap<>();
      Map<String, Integer> modules = new TreeMap<>();
      for (Object item : commands) {
        if (item instanceof RecordCommand command) {
          operations.merge(allowed(command.op(), OPERATIONS), 1, Integer::sum);
          if (command.kind() != null) modules.merge(allowed(command.kind(), kinds), 1, Integer::sum);
        }
      }
      values.put("operationCounts", operations);
      values.put("moduleCounts", modules);
      if (result instanceof List<?> ids) values.put("affectedCount", ids.size());
    } else if (event == TrackBehavior.Event.ACADEMIC_BATCH && args.length > 1 && args[1] instanceof BatchCommand command) {
      values.put("operation", allowed(command.op(), BATCHES));
      values.put("selectedCount", command.ids() == null ? 0 : command.ids().size());
      if (result instanceof Number count) values.put("affectedCount", count.intValue());
    }
    return values;
  }

  private String allowed(String value, Set<String> whitelist) {
    return value != null && whitelist.contains(value) ? value : "unknown";
  }
}
