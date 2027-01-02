package com.watchdog.service;

import com.watchdog.model.Monitor;

import java.time.Duration;

public final class AlertMessages {

    public record Message(String subject, String text) {}

    private AlertMessages() {}

    public static Message down(Monitor m, String error) {
        String reason = (error == null || error.isBlank()) ? "no details" : error;
        return new Message(
                "🔴 DOWN: " + label(m),
                "🔴 " + label(m) + " is DOWN\n"
                        + m.getUrl() + "\n"
                        + "Reason: " + reason + "\n"
                        + "It failed " + StatusEvaluator.FAILURES_BEFORE_DOWN + " checks in a row.");
    }

    /** downFor may be null when the start of the outage is unknown. */
    public static Message recovered(Monitor m, Duration downFor) {
        String text = "✅ " + label(m) + " is back UP\n" + m.getUrl();
        if (downFor != null) {
            text += "\nIt was down for " + formatDuration(downFor);
        }
        return new Message("✅ Back up: " + label(m), text);
    }

    public static String formatDuration(Duration d) {
        long s = Math.max(0, d.getSeconds());
        long h = s / 3600, min = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return h + "h " + min + "m";
        if (min > 0) return min + "m " + sec + "s";
        return sec + "s";
    }

    private static String label(Monitor m) {
        return (m.getName() == null || m.getName().isBlank()) ? m.getUrl() : m.getName();
    }
}
