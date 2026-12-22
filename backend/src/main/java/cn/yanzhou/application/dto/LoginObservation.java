package cn.yanzhou.application.dto;

import java.time.Instant;

public record LoginObservation(
    String attemptedLogin, String actorLogin, String channel, boolean succeeded,
    String errorCode, long durationMs, String requestId, Instant occurredAt) {}
