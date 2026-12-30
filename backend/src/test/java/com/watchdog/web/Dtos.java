package com.watchdog.web;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;

public final class Dtos {
    private Dtos() {}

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
}
