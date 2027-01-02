package com.watchdog.web;

import com.watchdog.repo.IncidentRepository;
import com.watchdog.security.AuthUser;
import com.watchdog.web.Dtos.IncidentView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/incidents")
@RequiredArgsConstructor
public class IncidentController {

    private final IncidentRepository incidents;

    @GetMapping
    public List<IncidentView> list(@AuthenticationPrincipal AuthUser user) {
        Instant now = Instant.now();
        return incidents.findTop100ByOwnerIdOrderByStartedAtDesc(user.id()).stream()
                .map(i -> IncidentView.of(i, now))
                .toList();
    }
}
