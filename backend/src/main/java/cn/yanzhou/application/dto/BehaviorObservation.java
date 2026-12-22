package cn.yanzhou.application.dto;

import java.time.Instant;

public record BehaviorObservation(
    String actorLogin, String eventName, boolean succeeded, String errorCode,
    long durationMs, String requestId, String properties, Instant occurredAt) {}
