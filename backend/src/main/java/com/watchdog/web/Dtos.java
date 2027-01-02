package com.watchdog.web;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import com.watchdog.model.AlertChannel;
import com.watchdog.model.Incident;
import java.time.Duration;

public final class Dtos {
    private Dtos() {}
    public record AuthRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password) {}

    public record AuthResponse(String token, String email, Long userId) {}

    public record MonitorRequest(
            @NotBlank String name,
            @NotBlank String url,
            @Min(30) int intervalSeconds,
            @Min(100) @Max(599) int expectedStatus) {}

    public record MonitorView(Long id, String name, String url, Monitor.Status status, boolean active,
                              int intervalSeconds, double uptime24h, Long lastResponseMs,
                              Instant lastCheckedAt, List<Long> recent) {}

    public record ResultView(Instant checkedAt, Integer statusCode, long responseMs,
                             boolean success, String error) {
        public static ResultView of(CheckResult r) {
            return new ResultView(r.getCheckedAt(), r.getStatusCode(), r.getResponseMs(), r.isSuccess(), r.getError());
        }
    }

    public record Summary(long total, long up, long down, double uptime24h, long avgResponseMs) {}
    public record AlertChannelRequest(@NotBlank String type, @NotBlank String destination) {}

    public record ChannelView(Long id, AlertChannel.Type type, String destination, Instant createdAt) {
        public static ChannelView of(AlertChannel c) {
            return new ChannelView(c.getId(), c.getType(), c.getDestination(), c.getCreatedAt());
        }
    }

    public record IncidentView(Long id, Long monitorId, String monitorName, String monitorUrl,
                           Instant startedAt, Instant resolvedAt, long durationSeconds,
                           String reason, boolean ongoing) {
        public static IncidentView of(Incident i, Instant now) {
            Instant end = i.getResolvedAt() != null ? i.getResolvedAt() : now;
            return new IncidentView(i.getId(), i.getMonitorId(), i.getMonitorName(), i.getMonitorUrl(),
                i.getStartedAt(), i.getResolvedAt(),
                Duration.between(i.getStartedAt(), end).getSeconds(),
                i.getReason(), i.getResolvedAt() == null);
        }
    }
}
