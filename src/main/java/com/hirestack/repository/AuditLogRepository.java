package com.hirestack.repository;

import com.hirestack.entity.AuditLog;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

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
                :accountEmail IS NULL
                OR (
                    a.entityType = 'USER'
                    AND a.entityId IN (
                    SELECT u.id
                    FROM User u
                    WHERE (
                            (:accountMatch = 'STARTS_WITH' AND u.email LIKE CONCAT(LOWER(:accountEmail), '%'))
                            OR (:accountMatch = 'CONTAINS' AND u.email LIKE CONCAT(CONCAT('%', LOWER(:accountEmail)), '%'))
                            OR (:accountMatch = 'EQUALS' AND u.email = LOWER(:accountEmail))
                          )
                    )
                )
              )
          AND (:fromDate IS NULL OR a.createdAt >= :fromDate)
          AND (:toDate IS NULL OR a.createdAt < :toDate)
        ORDER BY a.createdAt DESC
        """)
    List<AuditLog> findFiltered(
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("accountEmail") String accountEmail,
            @Param("accountMatch") String accountMatch,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate
    );

    @Query("""
        SELECT a
        FROM AuditLog a
        WHERE (:action IS NULL OR a.action = :action)
          AND (:entityType IS NULL OR a.entityType = :entityType)
          AND (
                :accountEmail IS NULL
                OR (
                    a.entityType = 'USER'
                    AND a.entityId IN (
                    SELECT u.id
                    FROM User u
                    WHERE (
                            (:accountMatch = 'STARTS_WITH' AND u.email LIKE CONCAT(LOWER(:accountEmail), '%'))
                            OR (:accountMatch = 'CONTAINS' AND u.email LIKE CONCAT(CONCAT('%', LOWER(:accountEmail)), '%'))
                            OR (:accountMatch = 'EQUALS' AND u.email = LOWER(:accountEmail))
                          )
                    )
                )
              )
          AND (:fromDate IS NULL OR a.createdAt >= :fromDate)
          AND (:toDate IS NULL OR a.createdAt < :toDate)
        ORDER BY a.createdAt DESC
        """)
    Slice<AuditLog> findFilteredPage(
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("accountEmail") String accountEmail,
            @Param("accountMatch") String accountMatch,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );

    @Query("""
        SELECT a
        FROM AuditLog a
        WHERE a.entityType = 'USER'
          AND a.entityId = :accountId
          AND (:action IS NULL OR a.action = :action)
          AND (:entityType IS NULL OR a.entityType = :entityType)
          AND (:fromDate IS NULL OR a.createdAt >= :fromDate)
          AND (:toDate IS NULL OR a.createdAt < :toDate)
        ORDER BY a.createdAt DESC
        """)
    Slice<AuditLog> findFilteredForAccountPage(
            @Param("accountId") Long accountId,
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );

    @Query("""
        SELECT a
        FROM AuditLog a
        WHERE a.entityType = 'USER'
          AND a.entityId = :accountId
          AND (:action IS NULL OR a.action = :action)
          AND (:entityType IS NULL OR a.entityType = :entityType)
          AND (:fromDate IS NULL OR a.createdAt >= :fromDate)
          AND (:toDate IS NULL OR a.createdAt < :toDate)
        ORDER BY a.createdAt DESC
        """)
    List<AuditLog> findFilteredForAccount(
            @Param("accountId") Long accountId,
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate
    );
}
