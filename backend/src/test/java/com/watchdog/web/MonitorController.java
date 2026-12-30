package com.watchdog.web;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import com.watchdog.repo.CheckResultRepository;
import com.watchdog.repo.MonitorRepository;
import com.watchdog.service.UrlGuard;
import com.watchdog.web.Dtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorRepository monitors;
    private final CheckResultRepository results;

    @GetMapping("/monitors")
    public List<MonitorView> list() {
        return monitors.findAll().stream().map(this::toView).toList();
    }

    @PostMapping("/monitors")
    @ResponseStatus(HttpStatus.CREATED)
    public MonitorView create(@Valid @RequestBody MonitorRequest req) {
        try {
            UrlGuard.assertPublic(req.url());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        Monitor m = new Monitor();
        m.setName(req.name());
        m.setUrl(req.url());
        m.setIntervalSeconds(req.intervalSeconds());
        m.setExpectedStatus(req.expectedStatus());
        return toView(monitors.save(m));
    }

    @PatchMapping("/monitors/{id}/toggle")
    public MonitorView toggle(@PathVariable Long id) {
        Monitor m = find(id);
        m.setActive(!m.isActive());
        m.setNextCheckAt(Instant.now());
        return toView(monitors.save(m));
    }

    @DeleteMapping("/monitors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        results.deleteByMonitorId(id);
        monitors.deleteById(id);
    }

    @GetMapping("/monitors/{id}/results")
    public List<ResultView> history(@PathVariable Long id) {
        return results.findTop60ByMonitorIdOrderByCheckedAtDesc(id).stream().map(ResultView::of).toList();
    }

    @GetMapping("/summary")
    public Summary summary() {
        List<Monitor> all = monitors.findAll();
        Instant since = Instant.now().minus(Duration.ofHours(24));
        long total = results.countByCheckedAtAfter(since);
        long ok = results.countBySuccessTrueAndCheckedAtAfter(since);
        Double avg = results.avgResponseSince(since);
        return new Summary(
                all.size(),
                all.stream().filter(m -> m.getStatus() == Monitor.Status.UP).count(),
                all.stream().filter(m -> m.getStatus() == Monitor.Status.DOWN).count(),
                total == 0 ? 100.0 : round(100.0 * ok / total),
                avg == null ? 0 : Math.round(avg));
    }

    private Monitor find(Long id) {
        return monitors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Monitor not found"));
    }

    // One query per monitor is fine for learning; replace with a grouped query when you scale.
    private MonitorView toView(Monitor m) {
        Instant since = Instant.now().minus(Duration.ofHours(24));
        long total = results.countByMonitorIdAndCheckedAtAfter(m.getId(), since);
        long ok = results.countByMonitorIdAndSuccessTrueAndCheckedAtAfter(m.getId(), since);
        List<Long> recent = new java.util.ArrayList<>(
                results.findTop60ByMonitorIdOrderByCheckedAtDesc(m.getId()).stream()
                        .limit(20).map(CheckResult::getResponseMs).toList());
        Collections.reverse(recent);
        return new MonitorView(m.getId(), m.getName(), m.getUrl(), m.getStatus(), m.isActive(),
                m.getIntervalSeconds(), total == 0 ? 100.0 : round(100.0 * ok / total),
                m.getLastResponseMs(), m.getLastCheckedAt(), recent);
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
