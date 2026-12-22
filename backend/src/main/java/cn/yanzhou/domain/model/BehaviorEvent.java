package cn.yanzhou.domain.model;

import java.time.Instant;

public record BehaviorEvent(
    long id, String actorLogin, String eventName, boolean succeeded, String errorCode,
    long durationMs, String requestId, String properties, Instant occurredAt) {}
