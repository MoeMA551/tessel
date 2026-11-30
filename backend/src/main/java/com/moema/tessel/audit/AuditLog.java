package com.moema.tessel.audit;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Writes one row to audit_log for every change: who did what, to which record.
 * Runs inside the caller's transaction, so the change and its log line are saved together or not at all.
 */
@Component
public class AuditLog {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public AuditLog(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public void record(Long actorId, String action, String targetType, Long targetId, Map<String, ?> details) {
        String detailsJson;
        try {
            detailsJson = json.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not write audit details", e);
        }
        jdbc.update(
                "INSERT INTO audit_log (actor_id, action, target_type, target_id, details) "
                        + "VALUES (?, ?, ?, ?, CAST(? AS jsonb))",
                actorId, action, targetType, targetId, detailsJson);
    }
}
