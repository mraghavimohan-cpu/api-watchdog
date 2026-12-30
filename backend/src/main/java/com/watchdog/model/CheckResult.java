package com.watchdog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(indexes = @Index(name = "idx_result_monitor_time", columnList = "monitorId, checkedAt"))
@Getter @Setter @NoArgsConstructor
public class CheckResult {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long monitorId;
    private Instant checkedAt;
    private Integer statusCode;
    private long responseMs;
    private boolean success;
    private String error;
}
