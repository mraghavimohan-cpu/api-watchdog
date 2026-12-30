package com.watchdog.repo;

import com.watchdog.model.CheckResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.util.Collection;
import java.time.Instant;
import java.util.List;

public interface CheckResultRepository extends JpaRepository<CheckResult, Long> {

    List<CheckResult> findTop60ByMonitorIdOrderByCheckedAtDesc(Long monitorId);

    long countByCheckedAtAfter(Instant t);
    long countBySuccessTrueAndCheckedAtAfter(Instant t);
    long countByMonitorIdAndCheckedAtAfter(Long monitorId, Instant t);
    long countByMonitorIdAndSuccessTrueAndCheckedAtAfter(Long monitorId, Instant t);

    @Query("select avg(r.responseMs) from CheckResult r where r.checkedAt > :t and r.success = true")
    Double avgResponseSince(Instant t);
    long countByMonitorIdInAndCheckedAtAfter(Collection<Long> monitorIds, Instant t);
    long countByMonitorIdInAndSuccessTrueAndCheckedAtAfter(Collection<Long> monitorIds, Instant t);

    @Query("select avg(r.responseMs) from CheckResult r where r.monitorId in :ids and r.checkedAt > :t and r.success = true")
    Double avgResponseForMonitorsSince(Collection<Long> ids, Instant t);
    
    @Modifying
    @Transactional
    void deleteByMonitorId(Long monitorId);
}
