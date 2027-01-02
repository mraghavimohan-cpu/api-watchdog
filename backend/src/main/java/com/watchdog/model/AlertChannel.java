package com.watchdog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor
public class AlertChannel {

    public enum Type { TELEGRAM, EMAIL }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    /** Telegram chat ID, or an email address. */
    @Column(nullable = false)
    private String destination;

    private Instant createdAt = Instant.now();
}