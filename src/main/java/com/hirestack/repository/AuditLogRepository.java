package com.hirestack.repository;

import com.hirestack.entity.AuditLog;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AuditLogRepository
        extends JpaRepository<AuditLog, Long> {

    List<AuditLog>
    findTop100ByOrderByCreatedAtDesc();

    @Query("""
        SELECT a
        FROM AuditLog a
        WHERE (:action IS NULL OR a.action = :action)
          AND (:entityType IS NULL OR a.entityType = :entityType)
          AND (
                :accountId IS NULL
                OR (
                    a.entityType = 'USER'
                    AND a.entityId = :accountId
                )
              )
          AND (:fromDate IS NULL OR a.createdAt >= :fromDate)
          AND (:toDate IS NULL OR a.createdAt < :toDate)
        ORDER BY a.createdAt DESC
        """)
    List<AuditLog> findFiltered(
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("accountId") Long accountId,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate
    );
}