package com.watchdog.repo;

import com.watchdog.model.Monitor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class MonitorRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    MonitorRepository monitors;

    private Monitor monitor(String name, boolean active, Instant nextCheckAt) {
        Monitor m = new Monitor();
        m.setName(name);
        m.setUrl("https://" + name + ".example.com");
        m.setActive(active);
        m.setNextCheckAt(nextCheckAt);
        return monitors.save(m);
    }

    @Test
    void findsOnlyActiveMonitorsThatAreDue() {
        Instant now = Instant.now();
        monitor("due", true, now.minusSeconds(10));
        monitor("later", true, now.plusSeconds(3600));
        monitor("paused", false, now.minusSeconds(10));

        List<Monitor> due = monitors.findByActiveTrueAndNextCheckAtLessThanEqual(now);

        assertThat(due).extracting(Monitor::getName).containsExactly("due");
    }
}