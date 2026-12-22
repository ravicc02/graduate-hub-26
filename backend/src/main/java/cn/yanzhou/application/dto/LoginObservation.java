package cn.yanzhou.application.dto;

import java.time.Instant;

public record LoginObservation(
    String userId, String username, String action, Integer loginType, boolean loginStatus,
    String failReason, String ip, String ipLocation, String userAgent, String deviceType,
    String deviceId, String os, String browser, String appVersion, String sessionId,
    String channel, long durationMs, String requestId, Instant occurredAt,
    Instant createdAt, Instant updatedAt) {}
