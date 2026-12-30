package com.watchdog.service;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import com.watchdog.service.StatusEvaluator.Transition;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class StatusEvaluatorTest {

    private static CheckResult result(boolean success) {
        CheckResult r = new CheckResult();
        r.setSuccess(success);
        r.setResponseMs(120);
        r.setCheckedAt(Instant.parse("2026-01-01T10:00:00Z"));
        return r;
    }

    @Test
    void firstSuccessMarksMonitorUp() {
        Monitor m = new Monitor();

        Transition t = StatusEvaluator.apply(m, result(true));

        assertThat(t).isEqualTo(Transition.NONE);
        assertThat(m.getStatus()).isEqualTo(Monitor.Status.UP);
    }

    @Test
    void needsThreeFailuresInARowToGoDown() {
        Monitor m = new Monitor();
        StatusEvaluator.apply(m, result(true));

        assertThat(StatusEvaluator.apply(m, result(false))).isEqualTo(Transition.NONE);
        assertThat(m.getStatus()).isEqualTo(Monitor.Status.UP);

        assertThat(StatusEvaluator.apply(m, result(false))).isEqualTo(Transition.NONE);
        assertThat(m.getStatus()).isEqualTo(Monitor.Status.UP);

        assertThat(StatusEvaluator.apply(m, result(false))).isEqualTo(Transition.WENT_DOWN);
        assertThat(m.getStatus()).isEqualTo(Monitor.Status.DOWN);
    }

    @Test
    void reportsTheOutageOnlyOnce() {
        Monitor m = new Monitor();
        for (int i = 0; i < 3; i++) StatusEvaluator.apply(m, result(false));

        assertThat(StatusEvaluator.apply(m, result(false))).isEqualTo(Transition.NONE);
        assertThat(StatusEvaluator.apply(m, result(false))).isEqualTo(Transition.NONE);
        assertThat(m.getStatus()).isEqualTo(Monitor.Status.DOWN);
    }

    @Test
    void recoversAndResetsTheFailureCounter() {
        Monitor m = new Monitor();
        for (int i = 0; i < 3; i++) StatusEvaluator.apply(m, result(false));

        Transition t = StatusEvaluator.apply(m, result(true));

        assertThat(t).isEqualTo(Transition.RECOVERED);
        assertThat(m.getStatus()).isEqualTo(Monitor.Status.UP);
        assertThat(m.getConsecutiveFailures()).isZero();
    }

    @Test
    void aSuccessInTheMiddleResetsTheCount() {
        Monitor m = new Monitor();
        StatusEvaluator.apply(m, result(false));
        StatusEvaluator.apply(m, result(false));
        StatusEvaluator.apply(m, result(true));
        StatusEvaluator.apply(m, result(false));
        StatusEvaluator.apply(m, result(false));

        assertThat(m.getStatus()).isNotEqualTo(Monitor.Status.DOWN);
        assertThat(m.getConsecutiveFailures()).isEqualTo(2);
    }

    @Test
    void remembersTheLatestCheckDetails() {
        Monitor m = new Monitor();
        CheckResult r = result(true);

        StatusEvaluator.apply(m, r);

        assertThat(m.getLastResponseMs()).isEqualTo(120);
        assertThat(m.getLastCheckedAt()).isEqualTo(r.getCheckedAt());
    }
}