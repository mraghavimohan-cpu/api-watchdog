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

    private final MonitorRepository monitors;
    private final CheckResultRepository results;
    private final CheckService checker;
    private final SimpMessagingTemplate ws;
    private final AlertService alerts;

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

            StatusEvaluator.Transition change = StatusEvaluator.apply(m, r);
            monitors.save(m);

            ws.convertAndSend("/topic/results/" + m.getOwnerId(),
                    new LiveResult(id, r.isSuccess(), r.getResponseMs(), r.getCheckedAt()));
            alerts.handle(m, r, change);
        } catch (Exception e) {
            log.error("Check failed for monitor {}", id, e);
        }
    }
}