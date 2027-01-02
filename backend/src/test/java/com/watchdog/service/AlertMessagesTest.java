package com.watchdog.service;

import com.watchdog.model.Monitor;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AlertMessagesTest {

    private Monitor monitor() {
        Monitor m = new Monitor();
        m.setName("Shop");
        m.setUrl("https://shop.example.com");
        return m;
    }

    @Test
    void downMessageNamesTheSiteUrlAndReason() {
        AlertMessages.Message msg = AlertMessages.down(monitor(), "Expected 200 but got 500");

        assertThat(msg.subject()).contains("DOWN").contains("Shop");
        assertThat(msg.text()).contains("https://shop.example.com").contains("Expected 200 but got 500");
    }

    @Test
    void downMessageCopesWithAMissingReason() {
        assertThat(AlertMessages.down(monitor(), null).text()).contains("no details");
    }

    @Test
    void recoveryMessageShowsHowLongItWasDown() {
        AlertMessages.Message msg = AlertMessages.recovered(monitor(), Duration.ofSeconds(125));

        assertThat(msg.subject()).contains("Back up");
        assertThat(msg.text()).contains("back UP").contains("down for 2m 5s");
    }

    @Test
    void recoveryMessageWithoutADurationOmitsIt() {
        assertThat(AlertMessages.recovered(monitor(), null).text()).doesNotContain("down for");
    }

    @Test
    void usesTheUrlWhenTheMonitorHasNoName() {
        Monitor m = new Monitor();
        m.setUrl("https://x.example.com");

        assertThat(AlertMessages.down(m, "boom").subject()).contains("https://x.example.com");
    }

    @Test
    void formatsDurations() {
        assertThat(AlertMessages.formatDuration(Duration.ofSeconds(45))).isEqualTo("45s");
        assertThat(AlertMessages.formatDuration(Duration.ofSeconds(125))).isEqualTo("2m 5s");
        assertThat(AlertMessages.formatDuration(Duration.ofSeconds(7500))).isEqualTo("2h 5m");
    }
}
