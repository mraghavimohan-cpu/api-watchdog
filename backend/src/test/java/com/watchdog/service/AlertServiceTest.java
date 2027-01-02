package com.watchdog.service;

import com.watchdog.model.AlertChannel;
import com.watchdog.model.CheckResult;
import com.watchdog.model.Incident;
import com.watchdog.model.Monitor;
import com.watchdog.repo.AlertChannelRepository;
import com.watchdog.repo.IncidentRepository;
import com.watchdog.service.StatusEvaluator.Transition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlertServiceTest {

    IncidentRepository incidents = mock(IncidentRepository.class);
    AlertChannelRepository channels = mock(AlertChannelRepository.class);
    AlertSender telegram = mock(AlertSender.class);
    AlertSender email = mock(AlertSender.class);
    AlertService service;

    @BeforeEach
    void setUp() {
        when(telegram.type()).thenReturn(AlertChannel.Type.TELEGRAM);
        when(email.type()).thenReturn(AlertChannel.Type.EMAIL);
        service = new AlertService(incidents, channels, List.of(telegram, email));
    }

    private Monitor monitor() {
        Monitor m = new Monitor();
        m.setId(10L);
        m.setOwnerId(1L);
        m.setName("Shop");
        m.setUrl("https://shop.example.com");
        return m;
    }

    private CheckResult result(boolean ok, String error) {
        CheckResult r = new CheckResult();
        r.setSuccess(ok);
        r.setError(error);
        r.setCheckedAt(Instant.parse("2026-01-01T10:00:00Z"));
        return r;
    }

    private AlertChannel channel(AlertChannel.Type type, String destination) {
        AlertChannel c = new AlertChannel();
        c.setOwnerId(1L);
        c.setType(type);
        c.setDestination(destination);
        return c;
    }

    @Test
    void goingDownOpensAnIncidentAndAlertsEveryChannel() throws Exception {
        when(channels.findByOwnerIdOrderByIdAsc(1L)).thenReturn(List.of(
                channel(AlertChannel.Type.TELEGRAM, "123456"),
                channel(AlertChannel.Type.EMAIL, "me@test.com")));

        service.handle(monitor(), result(false, "Expected 200 but got 500"), Transition.WENT_DOWN);

        ArgumentCaptor<Incident> saved = ArgumentCaptor.forClass(Incident.class);
        verify(incidents).save(saved.capture());
        assertThat(saved.getValue().getMonitorId()).isEqualTo(10L);
        assertThat(saved.getValue().getOwnerId()).isEqualTo(1L);
        assertThat(saved.getValue().getMonitorName()).isEqualTo("Shop");
        assertThat(saved.getValue().getResolvedAt()).isNull();
        assertThat(saved.getValue().getReason()).contains("500");

        verify(telegram).send(eq("123456"), contains("DOWN"), contains("Shop"));
        verify(email).send(eq("me@test.com"), contains("DOWN"), anyString());
    }

    @Test
    void oneBrokenChannelDoesNotStopTheOthers() throws Exception {
        when(channels.findByOwnerIdOrderByIdAsc(1L)).thenReturn(List.of(
                channel(AlertChannel.Type.TELEGRAM, "123456"),
                channel(AlertChannel.Type.EMAIL, "me@test.com")));
        doThrow(new IllegalStateException("telegram is down")).when(telegram).send(any(), any(), any());

        service.handle(monitor(), result(false, "boom"), Transition.WENT_DOWN);

        verify(email).send(eq("me@test.com"), anyString(), anyString());
    }

    @Test
    void theIncidentIsStillRecordedWhenThereAreNoChannels() throws Exception {
        when(channels.findByOwnerIdOrderByIdAsc(1L)).thenReturn(List.of());

        service.handle(monitor(), result(false, "boom"), Transition.WENT_DOWN);

        verify(incidents).save(any(Incident.class));
        verify(telegram, never()).send(any(), any(), any());
        verify(email, never()).send(any(), any(), any());
    }

    @Test
    void recoveryClosesTheIncidentAndReportsTheDuration() throws Exception {
        Incident open = new Incident();
        open.setMonitorId(10L);
        open.setStartedAt(Instant.now().minusSeconds(125));
        when(incidents.findFirstByMonitorIdAndResolvedAtIsNull(10L)).thenReturn(Optional.of(open));
        when(channels.findByOwnerIdOrderByIdAsc(1L)).thenReturn(List.of(channel(AlertChannel.Type.TELEGRAM, "123456")));

        service.handle(monitor(), result(true, null), Transition.RECOVERED);

        assertThat(open.getResolvedAt()).isNotNull();
        verify(incidents).save(open);
        verify(telegram).send(eq("123456"), contains("Back up"), contains("down for"));
    }

    @Test
    void recoveryWithoutAnOpenIncidentStillSendsTheAlert() throws Exception {
        when(channels.findByOwnerIdOrderByIdAsc(1L)).thenReturn(List.of(channel(AlertChannel.Type.TELEGRAM, "123456")));

        service.handle(monitor(), result(true, null), Transition.RECOVERED);

        verify(incidents, never()).save(any());
        verify(telegram).send(eq("123456"), anyString(), anyString());
    }

    @Test
    void noTransitionMeansNoAction() {
        service.handle(monitor(), result(false, "boom"), Transition.NONE);

        verify(incidents, never()).save(any());
        verify(channels, never()).findByOwnerIdOrderByIdAsc(any());
    }

    @Test
    void monitorsWithoutAnOwnerAreIgnored() {
        Monitor m = monitor();
        m.setOwnerId(null);

        service.handle(m, result(false, "boom"), Transition.WENT_DOWN);

        verify(incidents, never()).save(any());
    }
}