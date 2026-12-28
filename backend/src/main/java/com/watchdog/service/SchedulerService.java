package com.watchdog.service;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import com.watchdog.repo.CheckResultRepository;
import com.watchdog.repo.MonitorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SchedulerService {

    private static final int FAILURES_BEFORE_DOWN = 3;

    private final MonitorRepository monitors;
    private final CheckResultRepository results;
    private final CheckService checker;
    private final SimpMessagingTemplate ws;

    // Virtual threads: thousands of slow network checks cost almost nothing.
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

    public record LiveResult(Long monitorId, boolean success, long responseMs, Instant checkedAt) {}

    @Scheduled(fixedDelay = 5000)
    public void tick() {
        Instant now = Instant.now();
        for (Monitor m : monitors.findByActiveTrueAndNextCheckAtLessThanEqual(now)) {
            // Reserve the next slot first so the same monitor is not picked twice.
            m.setNextCheckAt(now.plusSeconds(m.getIntervalSeconds()));
            monitors.save(m);
            Long id = m.getId();
            pool.submit(() -> process(id));
        }
    }

    private void process(Long id) {
        try {
            Monitor m = monitors.findById(id).orElse(null);
            if (m == null) return;

            CheckResult r = checker.check(m);
            results.save(r);

            boolean wasDown = m.getStatus() == Monitor.Status.DOWN;
            if (r.isSuccess()) {
                m.setConsecutiveFailures(0);
                m.setStatus(Monitor.Status.UP);
                if (wasDown) log.info("RECOVERED: {} is back up", m.getUrl()); // TODO: send recovery alert
            } else {
                m.setConsecutiveFailures(m.getConsecutiveFailures() + 1);
                if (m.getConsecutiveFailures() >= FAILURES_BEFORE_DOWN && !wasDown) {
                    m.setStatus(Monitor.Status.DOWN);
                    log.warn("DOWN: {} failed {} times", m.getUrl(), FAILURES_BEFORE_DOWN); // TODO: email/Telegram
                }
            }
            m.setLastCheckedAt(r.getCheckedAt());
            m.setLastResponseMs(r.getResponseMs());
            monitors.save(m);

            ws.convertAndSend("/topic/results",
                    new LiveResult(id, r.isSuccess(), r.getResponseMs(), r.getCheckedAt()));
        } catch (Exception e) {
            log.error("Check failed for monitor {}", id, e);
        }
    }
}
