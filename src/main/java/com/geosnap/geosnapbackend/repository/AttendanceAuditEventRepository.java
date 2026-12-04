package com.geosnap.geosnapbackend.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * [REPOSITORIO - TABLA attendance_audit_events] Guarda trazas de auditoría de cada comprobación de fichaje.
 *
 * Llamado por: AttendanceService justo después de guardar un AttendanceRecord en PostgreSQL.
 * Usa JdbcTemplate con SQL directo (igual que CompanyMembershipRepository) para insertar cómodamente
 * la columna JSONB 'details' sin añadir dependencias ni complejidad extra en Hibernate.
 */
@Repository
public class AttendanceAuditEventRepository {

    private final JdbcTemplate jdbcTemplate;

    public AttendanceAuditEventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Inserta un evento de auditoría (ej. GEOFENCE_CHECK, MOCK_LOCATION_CHECK, REAL_TIME_CAPTURE_CHECK)
     * indicando si la comprobación pasó (passed = true/false) y sus detalles en JSON.
     */
    public void recordEvent(UUID attendanceRecordId, UUID userId, String eventType, boolean passed, String detailsJson) {
        jdbcTemplate.update("""
                INSERT INTO attendance_audit_events (attendance_record_id, user_id, event_type, passed, details)
                VALUES (?, ?, ?, ?, CAST(? AS jsonb))
                """, attendanceRecordId, userId, eventType, passed, detailsJson);
    }
}
