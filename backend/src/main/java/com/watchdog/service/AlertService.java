package com.watchdog.service;

import com.watchdog.model.AlertChannel;
import com.watchdog.model.CheckResult;
import com.watchdog.model.Incident;
import com.watchdog.model.Monitor;
import com.watchdog.repo.AlertChannelRepository;
import com.watchdog.repo.IncidentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AlertService {

    private final IncidentRepository incidents;
    private final AlertChannelRepository channels;
    private final Map<AlertChannel.Type, AlertSender> senders;

    public AlertService(IncidentRepository incidents, AlertChannelRepository channels, List<AlertSender> senders) {
        this.incidents = incidents;
        this.channels = channels;
        this.senders = senders.stream().collect(Collectors.toMap(AlertSender::type, Function.identity()));
    }

    /** Called after every check. Does nothing unless the monitor just went down or recovered. */
    public void handle(Monitor m, CheckResult r, StatusEvaluator.Transition change) {
        if (change == StatusEvaluator.Transition.NONE || m.getOwnerId() == null) return;
        if (change == StatusEvaluator.Transition.WENT_DOWN) {
            onDown(m, r);
        } else {
            onRecovered(m);
        }
    }

    /** Sends a test message. Throws if the channel is not set up properly, so the UI can show why. */
    public void sendTest(AlertChannel channel) throws Exception {
        AlertSender sender = senders.get(channel.getType());
        if (sender == null) throw new IllegalStateException("No sender for " + channel.getType());
        sender.send(channel.getDestination(), "Watchdog test alert",
                "✅ This is a test alert from API Watchdog. Your alerts are working.");
    }

    private void onDown(Monitor m, CheckResult r) {
        log.warn("DOWN: {} ({})", m.getName(), m.getUrl());

        Incident incident = new Incident();
        incident.setMonitorId(m.getId());
        incident.setOwnerId(m.getOwnerId());
        incident.setMonitorName(m.getName());
        incident.setMonitorUrl(m.getUrl());
        incident.setStartedAt(r.getCheckedAt() != null ? r.getCheckedAt() : Instant.now());
        incident.setReason(truncate(r.getError(), 500));
        incidents.save(incident);

        notifyOwner(m.getOwnerId(), AlertMessages.down(m, r.getError()));
    }

    private void onRecovered(Monitor m) {
        log.info("RECOVERED: {} ({})", m.getName(), m.getUrl());

        Instant now = Instant.now();
        Duration downFor = incidents.findFirstByMonitorIdAndResolvedAtIsNull(m.getId())
                .map(incident -> {
                    incident.setResolvedAt(now);
                    incidents.save(incident);
                    return Duration.between(incident.getStartedAt(), now);
                })
                .orElse(null);

        notifyOwner(m.getOwnerId(), AlertMessages.recovered(m, downFor));
    }

    private void notifyOwner(Long ownerId, AlertMessages.Message message) {
        for (AlertChannel channel : channels.findByOwnerIdOrderByIdAsc(ownerId)) {
            AlertSender sender = senders.get(channel.getType());
            if (sender == null) continue;
            try {
                sender.send(channel.getDestination(), message.subject(), message.text());
            } catch (Exception e) {
                // One broken channel must never stop the others.
                log.warn("Alert via {} failed: {}", channel.getType(), e.getMessage());
            }
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}