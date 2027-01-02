package com.watchdog.web;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import com.watchdog.repo.CheckResultRepository;
import com.watchdog.repo.MonitorRepository;
import com.watchdog.security.AuthUser;
import com.watchdog.service.UrlGuard;
import com.watchdog.web.Dtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.watchdog.repo.IncidentRepository;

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
    private final IncidentRepository incidents;

    @GetMapping("/monitors")
    public List<MonitorView> list(@AuthenticationPrincipal AuthUser user) {
        return monitors.findByOwnerId(user.id()).stream().map(this::toView).toList();
    }

    @PostMapping("/monitors")
    @ResponseStatus(HttpStatus.CREATED)
    public MonitorView create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody MonitorRequest req) {
        try {
            UrlGuard.assertPublic(req.url());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        Monitor m = new Monitor();
        m.setOwnerId(user.id());
        m.setName(req.name());
        m.setUrl(req.url());
        m.setIntervalSeconds(req.intervalSeconds());
        m.setExpectedStatus(req.expectedStatus());
        return toView(monitors.save(m));
    }

    @PatchMapping("/monitors/{id}/toggle")
    public MonitorView toggle(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        Monitor m = findOwned(id, user);
        m.setActive(!m.isActive());
        m.setNextCheckAt(Instant.now());
        return toView(monitors.save(m));
    }

    @DeleteMapping("/monitors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        Monitor m = findOwned(id, user);
        results.deleteByMonitorId(m.getId());
        incidents.deleteByMonitorId(m.getId());
        monitors.delete(m);
    }

    @GetMapping("/monitors/{id}/results")
    public List<ResultView> history(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        Monitor m = findOwned(id, user);
        return results.findTop60ByMonitorIdOrderByCheckedAtDesc(m.getId()).stream().map(ResultView::of).toList();
    }

    @GetMapping("/summary")
    public Summary summary(@AuthenticationPrincipal AuthUser user) {
        List<Monitor> mine = monitors.findByOwnerId(user.id());
        if (mine.isEmpty()) {
            return new Summary(0, 0, 0, 100.0, 0);
        }
        List<Long> ids = mine.stream().map(Monitor::getId).toList();
        Instant since = Instant.now().minus(Duration.ofHours(24));
        long total = results.countByMonitorIdInAndCheckedAtAfter(ids, since);
        long ok = results.countByMonitorIdInAndSuccessTrueAndCheckedAtAfter(ids, since);
        Double avg = results.avgResponseForMonitorsSince(ids, since);
        return new Summary(
                mine.size(),
                mine.stream().filter(m -> m.getStatus() == Monitor.Status.UP).count(),
                mine.stream().filter(m -> m.getStatus() == Monitor.Status.DOWN).count(),
                total == 0 ? 100.0 : round(100.0 * ok / total),
                avg == null ? 0 : Math.round(avg));
    }

    private Monitor findOwned(Long id, AuthUser user) {
        return monitors.findByIdAndOwnerId(id, user.id())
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