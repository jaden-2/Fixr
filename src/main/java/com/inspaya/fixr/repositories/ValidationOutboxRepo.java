package com.inspaya.fixr.repositories;


import com.inspaya.fixr.entities.ValidationOutboxEvent;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ValidationOutboxRepo extends JpaRepository<ValidationOutboxEvent, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    select e from ValidationOutboxEvent e where e.processedAt is null 
        and (e.nextAttemptAt is null or e.nextAttemptAt <= :now) order by e.createdAt asc
    """)
    List<ValidationOutboxEvent> findPendingForUpdate(@Param("now") Instant now, PageRequest pageRequest);
}
