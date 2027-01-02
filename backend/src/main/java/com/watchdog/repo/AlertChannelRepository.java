package com.watchdog.repo;

import com.watchdog.model.AlertChannel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertChannelRepository extends JpaRepository<AlertChannel, Long> {
    List<AlertChannel> findByOwnerIdOrderByIdAsc(Long ownerId);
    Optional<AlertChannel> findByIdAndOwnerId(Long id, Long ownerId);
    long countByOwnerId(Long ownerId);
    boolean existsByOwnerIdAndTypeAndDestination(Long ownerId, AlertChannel.Type type, String destination);
}