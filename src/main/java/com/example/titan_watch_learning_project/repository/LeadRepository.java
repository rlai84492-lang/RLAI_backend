package com.example.titan_watch_learning_project.repository;

import com.example.titan_watch_learning_project.entity.Lead;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface LeadRepository extends JpaRepository<Lead, Long> {



    // ✅ FIX 1 — Deduplicated: date range only
    @Query(
            value = """
        SELECT * FROM leads l
        WHERE l.id IN (
            SELECT MIN(id) FROM leads
            WHERE created_at >= :from AND created_at < :to
            GROUP BY phone, lead_type, DATE(created_at)
        )
        ORDER BY l.created_at DESC
        """,
            countQuery = """
        SELECT COUNT(*) FROM (
            SELECT MIN(id) FROM leads
            WHERE created_at >= :from AND created_at < :to
            GROUP BY phone, lead_type, DATE(created_at)
        ) AS deduped
        """,
            nativeQuery = true
    )
    Page<Lead> findByDateRange(
            @Param("from") LocalDateTime from,
            @Param("to")   LocalDateTime to,
            Pageable pageable
    );


    // ✅ FIX 2 — Deduplicated: with flow/stepName filter
    @Query(
            value = """
        SELECT * FROM leads l
        WHERE l.id IN (
            SELECT MIN(id) FROM leads
            WHERE (flow = :flow OR step_name LIKE :stepPattern)
              AND created_at >= :from AND created_at < :to
            GROUP BY phone, lead_type, DATE(created_at)
        )
        ORDER BY l.created_at DESC
        """,
            countQuery = """
        SELECT COUNT(*) FROM (
            SELECT MIN(id) FROM leads
            WHERE (flow = :flow OR step_name LIKE :stepPattern)
              AND created_at >= :from AND created_at < :to
            GROUP BY phone, lead_type, DATE(created_at)
        ) AS deduped
        """,
            nativeQuery = true
    )
    Page<Lead> findByFlowOrStepPatternAndDateRange(
            @Param("flow")        String flow,
            @Param("stepPattern") String stepPattern,
            @Param("from")        LocalDateTime from,
            @Param("to")          LocalDateTime to,
            Pageable pageable
    );

    /** Legacy — no date filter, for export/settings pages. */
    List<Lead> findAllByOrderByCreatedAtDesc();

    List<Lead> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);



    // ✅ NEW — Duplicate lead prevention
    boolean existsByPhoneAndLeadTypeAndCreatedAtBetween(
            String phone,
            Lead.LeadType leadType,
            LocalDateTime from,
            LocalDateTime to
    );

}