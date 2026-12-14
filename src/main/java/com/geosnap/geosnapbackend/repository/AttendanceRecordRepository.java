package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * [REPOSITORIO - TABLA attendance_records] Acceso a los registros de fichaje mediante Spring Data JPA.
 *
 * Llamado por: AttendanceService para:
 * - comprobar idempotencia (findByCompanyIdAndClientRequestId),
 * - guardar el fichaje en PostgreSQL (saveAndFlush),
 * - consultar el historial paginado de un empleado (findByCompanyIdAndUserIdOrderByOccurredAtDesc),
 * - consultar todos los fichajes de una empresa para supervisores/admins (con o sin filtro de status).
 */
public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    Optional<AttendanceRecord> findByCompanyIdAndClientRequestId(UUID companyId, String clientRequestId);

    // Spring Data JPA genera automáticamente:
    // SELECT ... FROM attendance_records WHERE company_id = ? AND user_id = ? ORDER BY occurred_at DESC LIMIT ? OFFSET ?
    Page<AttendanceRecord> findByCompanyIdAndUserIdOrderByOccurredAtDesc(UUID companyId, UUID userId, Pageable pageable);

    // Vista de empresa sin filtro de estado (usa el índice idx_attendance_records_company_occurred de V2).
    Page<AttendanceRecord> findByCompanyIdOrderByOccurredAtDesc(UUID companyId, Pageable pageable);

    // Vista de empresa filtrada por estado (ej. ?status=MOCK_LOCATION o ?status=OUTSIDE_RADIUS).
    Page<AttendanceRecord> findByCompanyIdAndStatusOrderByOccurredAtDesc(UUID companyId, AttendanceStatus status, Pageable pageable);
}
