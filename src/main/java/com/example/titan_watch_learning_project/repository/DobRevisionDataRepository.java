package com.example.titan_watch_learning_project.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DobRevisionDataRepository — ONLY native SQL queries.
 * Koi business logic yahan nahi — date-range resolution,
 * step-name knowledge, response shaping sab Service layer mein hai.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class DobRevisionDataRepository {

    private final JdbcTemplate jdbcTemplate;
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    // ════════════════════════════════════════════════════════════
    // ── PENDING — bot_sessions abhi PENDING step pe ─────────────
    // ════════════════════════════════════════════════════════════

    /**
     * Sessions jinka current_step diye gaye list mein se koi ek hai,
     * aur last_activity diye gaye date-range ke andar hai.
     */
    public List<Map<String, Object>> findPendingByStepsAndDate(
            List<String> steps, LocalDateTime from, LocalDateTime to
    ) {
        String placeholders = String.join(",", steps.stream().map(s -> "?").toList());

        String sql =
                "SELECT " +
                        "    bs.id, " +
                        "    bs.phone, " +
                        "    COALESCE(c1.name, c2.name, 'WhatsApp User') AS customer_name, " +
                        "    bs.current_step, " +
                        "    bs.session_start, " +
                        "    bs.last_activity " +
                        "FROM bot_sessions bs " +
                        "LEFT JOIN customers c1 ON c1.id = bs.customer_id " +
                        "LEFT JOIN customers c2 ON c2.phone = bs.phone AND bs.customer_id IS NULL " +
                        "WHERE bs.current_step IN (" + placeholders + ") " +
                        "AND bs.last_activity >= ? AND bs.last_activity < ? " +
                        "ORDER BY bs.last_activity DESC";

        List<Object> params = new ArrayList<>(steps);
        params.add(from);
        params.add(to);

        try {
            return jdbcTemplate.query(sql, params.toArray(), (rs, rowNum) -> {
                try {
                    return mapPendingRow(rs);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (Exception e) {
            log.warn("findPendingByStepsAndDate failed: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

//new query


//    public List<Map<String, Object>> findPendingByStepsAndDate(
//            List<String> steps, LocalDateTime from, LocalDateTime to
//    ) {
//        String placeholders = String.join(",", steps.stream().map(s -> "?").toList());
//
//        // OR wala join index use nahi karta (full scan) -> 2 alag joins, dono indexed
//        String sql =
//                "SELECT " +
//                        "    bs.id, " +
//                        "    bs.phone, " +
//                        "    COALESCE(c1.name, c2.name, 'WhatsApp User') AS customer_name, " +
//                        "    bs.current_step, " +
//                        "    bs.session_start, " +
//                        "    bs.last_activity " +
//                        "FROM bot_sessions bs " +
//                        "LEFT JOIN customers c1 ON c1.id = bs.customer_id " +
//                        "LEFT JOIN customers c2 ON c2.phone = bs.phone " +
//                        "WHERE bs.current_step IN (" + placeholders + ") " +
//                        "AND bs.last_activity >= ? AND bs.last_activity < ? " +
//                        "ORDER BY bs.last_activity DESC";
//
//        List<Object> params = new ArrayList<>(steps);
//        params.add(from);
//        params.add(to);
//
//        try {
//            return jdbcTemplate.query(sql, params.toArray(), (rs, rowNum) -> {
//                try {
//                    return mapPendingRow(rs);
//                } catch (Exception e) {
//                    throw new RuntimeException(e);
//                }
//            });
//        } catch (Exception e) {
//            log.warn("findPendingByStepsAndDate failed: {}", e.getMessage());
//            return new ArrayList<>();
//        }
//    }








    /** Sirf COUNT — box ke liye, rows fetch nahi karta. */
    public long countPendingByStepsAndDate(
            List<String> steps, LocalDateTime from, LocalDateTime to
    ) {
        String placeholders = String.join(",", steps.stream().map(s -> "?").toList());

        String sql =
                "SELECT COUNT(*) FROM bot_sessions bs " +
                        "WHERE bs.current_step IN (" + placeholders + ") " +
                        "AND bs.last_activity >= ? AND bs.last_activity < ?";

        List<Object> params = new ArrayList<>(steps);
        params.add(from);
        params.add(to);

        try {
            Long c = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
            return c != null ? c : 0L;
        } catch (Exception e) {
            log.warn("countPendingByStepsAndDate failed: {}", e.getMessage());
            return 0L;
        }
    }

    // ════════════════════════════════════════════════════════════
    // ── FILLED — customers table mein date already set hai ──────
    // ════════════════════════════════════════════════════════════

//    /**
//     * Customers jinka date_of_birth ya anniversary_date already
//     * set hai (diye gaye date-range ke andar created/updated).
//     */
//    public List<Map<String, Object>> findFilledCustomersByDate(LocalDateTime from, LocalDateTime to) {
//        String sql =
//                "SELECT " +
//                        "    c.id, " +
//                        "    c.name, " +
//                        "    c.phone, " +
//                        "    c.date_of_birth, " +
//                        "    c.anniversary_date, " +
//                        "    c.created_at " +
//                        "FROM customers c " +
//                        "WHERE (c.date_of_birth IS NOT NULL OR c.anniversary_date IS NOT NULL) " +
//                        "AND c.created_at >= ? AND c.created_at < ? " +
//                        "ORDER BY c.created_at DESC";
//
//        try {
//            return jdbcTemplate.query(sql, new Object[]{from, to}, (rs, rowNum) -> {
//                try {
//                    return mapFilledRow(rs);
//                } catch (Exception e) {
//                    throw new RuntimeException(e);
//                }
//            });
//        } catch (Exception e) {
//            log.warn("findFilledCustomersByDate failed: {}", e.getMessage());
//            return new ArrayList<>();
//        }
//    }
//
//    /** Sirf COUNT — box ke liye. */
//    public long countFilledCustomersByDate(LocalDateTime from, LocalDateTime to) {
//        try {
//            String sql =
//                    "SELECT COUNT(*) FROM customers c " +
//                            "WHERE (c.date_of_birth IS NOT NULL OR c.anniversary_date IS NOT NULL) " +
//                            "AND c.created_at >= ? AND c.created_at < ?";
//            Long c = jdbcTemplate.queryForObject(sql, Long.class, from, to);
//            return c != null ? c : 0L;
//        } catch (Exception e) {
//            log.warn("countFilledCustomersByDate failed: {}", e.getMessage());
//            return 0L;
//        }
//    }





    /**
     * Revised = customer ne correction step par VALID date bheji (REGEXP) aur wo customers table mein save hui.
     * Har customer + type (DOB / Anniversary) ki PEHLI valid submission, range ke andar (messages.sent_at).
     * Wahi logic jo Aug–Sep client report mein use hua.
     */
    private static final String REVISED_SQL =
            "SELECT * FROM ( " +
                    "  SELECT " +
                    "    CASE WHEN m.step_name = 'BIRTHDAY_T10_DOB_CORRECTION_PENDING' THEN 'DOB' ELSE 'ANNIVERSARY' END AS revision_type, " +
                    "    c.id               AS customer_id, " +
                    "    c.name             AS name, " +
                    "    c.phone            AS phone, " +
                    "    c.date_of_birth    AS date_of_birth, " +
                    "    c.anniversary_date AS anniversary_date, " +
                    "    c.store_code       AS store_code, " +
                    "    c.created_at       AS created_at, " +
                    "    m.message_content  AS user_entered, " +
                    "    m.sent_at          AS submitted_at, " +
                    "    ROW_NUMBER() OVER (PARTITION BY m.phone, m.step_name ORDER BY m.sent_at ASC) AS rn " +
                    "  FROM messages m " +
                    "  JOIN customers c ON c.phone = m.phone " +
                    "  WHERE m.direction = 'INBOUND' " +
                    "    AND m.step_name IN ('BIRTHDAY_T10_DOB_CORRECTION_PENDING','ANNIVERSARY_T10_DATE_CORRECTION_PENDING') " +
                    "    AND m.sent_at >= ? AND m.sent_at < ? " +
                    "    AND m.message_content REGEXP '[0-9]{1,2}[-/. ]+[0-9]{1,2}[-/. ]+[0-9]{2,4}' " +
                    "    AND ( (m.step_name = 'BIRTHDAY_T10_DOB_CORRECTION_PENDING'     AND c.date_of_birth    IS NOT NULL) " +
                    "       OR (m.step_name = 'ANNIVERSARY_T10_DATE_CORRECTION_PENDING' AND c.anniversary_date IS NOT NULL) ) " +
                    ") t WHERE t.rn = 1 ";

    /** Sirf COUNT — box ke liye. Bot se revise hui dates (valid + saved). */
    public long countFilledCustomersByDate(LocalDateTime from, LocalDateTime to) {
        try {
            String sql = "SELECT COUNT(*) FROM (" + REVISED_SQL + ") x";
            Long c = jdbcTemplate.queryForObject(sql, Long.class, from, to);
            return c != null ? c : 0L;
        } catch (Exception e) {
            log.warn("countFilledCustomersByDate failed: {}", e.getMessage());
            return 0L;
        }
    }

    /** Table ke liye rows — har customer + type ki ek row (pehli valid submission). */
    public List<Map<String, Object>> findFilledCustomersByDate(LocalDateTime from, LocalDateTime to) {
        try {
            String sql = REVISED_SQL + "ORDER BY t.submitted_at DESC";
            return jdbcTemplate.query(sql, (rs, i) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                java.sql.Date dob     = rs.getDate("date_of_birth");
                java.sql.Date anniv   = rs.getDate("anniversary_date");
                java.sql.Timestamp cr = rs.getTimestamp("created_at");
                java.sql.Timestamp sb = rs.getTimestamp("submitted_at");
//                row.put("customerId",      rs.getLong("customer_id"));
//                row.put("name",            rs.getString("name"));


                row.put("id",              rs.getLong("customer_id"));
                row.put("customerName",    rs.getString("name") == null ? "" : rs.getString("name"));


                row.put("phone",           rs.getString("phone"));
                row.put("revisionType",    rs.getString("revision_type"));          // DOB / ANNIVERSARY
                row.put("dateOfBirth",     dob   == null ? null : dob.toLocalDate().toString());
                row.put("anniversaryDate", anniv == null ? null : anniv.toLocalDate().toString());
                row.put("userEntered",     rs.getString("user_entered"));
                row.put("storeCode",       rs.getString("store_code"));
                row.put("createdAt",       cr == null ? null : cr.toLocalDateTime().toString());
                row.put("submittedAt",     sb == null ? null : sb.toLocalDateTime().toString());
                return row;
            }, from, to);
        } catch (Exception e) {
            log.warn("findFilledCustomersByDate failed: {}", e.getMessage());
            return List.of();
        }
    }

    // ════════════════════════════════════════════════════════════
    // ── ROW MAPPERS — pure column → field ────────────────────────
    // ════════════════════════════════════════════════════════════

    private Map<String, Object> mapPendingRow(ResultSet rs) throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id",           rs.getLong("id"));
        row.put("customerName", safe(rs, "customer_name"));
        row.put("phone",        safe(rs, "phone"));
        row.put("currentStep",  safe(rs, "current_step"));
        row.put("requestedAt",  toIso(rs, "session_start"));
        row.put("lastActivity", toIso(rs, "last_activity"));
        return row;
    }

    private Map<String, Object> mapFilledRow(ResultSet rs) throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id",              rs.getLong("id"));
        row.put("customerName",    safe(rs, "name"));
        row.put("phone",           safe(rs, "phone"));
        row.put("dateOfBirth",     rs.getDate("date_of_birth")    != null ? rs.getDate("date_of_birth").toString()    : null);
        row.put("anniversaryDate", rs.getDate("anniversary_date") != null ? rs.getDate("anniversary_date").toString() : null);
        row.put("createdAt",       toIso(rs, "created_at"));
        return row;
    }

    // ════════════════════════════════════════════════════════════
    // ── JDBC UTILITIES ─────────────────────────────────────────
    // ════════════════════════════════════════════════════════════

    private String safe(ResultSet rs, String column) {
        try {
            String v = rs.getString(column);
            return v == null ? "" : v;
        } catch (Exception e) { return ""; }
    }

    private String toIso(ResultSet rs, String column) {
        try {
            return rs.getTimestamp(column) == null ? null : ISO.format(rs.getTimestamp(column).toLocalDateTime());
        } catch (Exception e) { return null; }
    }
}