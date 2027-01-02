package com.watchdog.repo;

import com.watchdog.model.Incident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    List<Incident> findTop100ByOwnerIdOrderByStartedAtDesc(Long ownerId);
    Optional<Incident> findFirstByMonitorIdAndResolvedAtIsNull(Long monitorId);

    @Modifying
    @Transactional
    void deleteByMonitorId(Long monitorId);
}