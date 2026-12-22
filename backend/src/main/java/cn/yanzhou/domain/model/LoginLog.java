package cn.yanzhou.domain.model;

import java.time.Instant;

public record LoginLog(
    long id, String attemptedLogin, String actorLogin, String channel, boolean succeeded,
    String errorCode, long durationMs, String requestId, Instant occurredAt) {}
