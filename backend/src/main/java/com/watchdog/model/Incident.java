package com.watchdog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(indexes = @Index(name = "idx_incident_owner_started", columnList = "ownerId, startedAt"))
@Getter @Setter @NoArgsConstructor
public class Incident {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long monitorId;
    private Long ownerId;

    // Copied from the monitor so the history still makes sense after a rename.
    private String monitorName;
    private String monitorUrl;

    private Instant startedAt;

    /** Null while the outage is still going on. */
    private Instant resolvedAt;

    @Column(length = 500)
    private String reason;
}