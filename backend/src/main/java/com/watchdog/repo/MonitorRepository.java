package com.watchdog.repo;

import com.watchdog.model.Monitor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface MonitorRepository extends JpaRepository<Monitor, Long> {
    List<Monitor> findByActiveTrueAndNextCheckAtLessThanEqual(Instant now);
}
