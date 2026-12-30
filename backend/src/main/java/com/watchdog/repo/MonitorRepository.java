package com.watchdog.repo;

import com.watchdog.model.Monitor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

import java.time.Instant;
import java.util.List;

public interface MonitorRepository extends JpaRepository<Monitor, Long> {
    List<Monitor> findByActiveTrueAndNextCheckAtLessThanEqual(Instant now);
    List<Monitor> findByOwnerId(Long ownerId);
    Optional<Monitor> findByIdAndOwnerId(Long id, Long ownerId);
}
