package com.watchdog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor
public class Monitor {

    public enum Status { UNKNOWN, UP, DOWN }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long ownerId;
    private String name;

    @Column(nullable = false)
    private String url;

    private int intervalSeconds = 60;
    private int expectedStatus = 200;
    private int timeoutMs = 10_000;
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    private Status status = Status.UNKNOWN;

    private int consecutiveFailures = 0;
    private Instant nextCheckAt = Instant.now();
    private Instant lastCheckedAt;
    private Long lastResponseMs;
}
