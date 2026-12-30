package com.watchdog.service;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;

/**
 * The "3 failures in a row means DOWN" rule, kept free of Spring and the database
 * so it can be unit tested in milliseconds.
 */
public final class StatusEvaluator {

    public static final int FAILURES_BEFORE_DOWN = 3;

    public enum Transition { NONE, WENT_DOWN, RECOVERED }

    private StatusEvaluator() {}

    public static Transition apply(Monitor m, CheckResult r) {
        boolean wasDown = m.getStatus() == Monitor.Status.DOWN;

        m.setLastCheckedAt(r.getCheckedAt());
        m.setLastResponseMs(r.getResponseMs());

        if (r.isSuccess()) {
            m.setConsecutiveFailures(0);
            m.setStatus(Monitor.Status.UP);
            return wasDown ? Transition.RECOVERED : Transition.NONE;
        }

        int failures = m.getConsecutiveFailures() + 1;
        m.setConsecutiveFailures(failures);
        if (failures >= FAILURES_BEFORE_DOWN && !wasDown) {
            m.setStatus(Monitor.Status.DOWN);
            return Transition.WENT_DOWN;
        }
        return Transition.NONE;
    }
}