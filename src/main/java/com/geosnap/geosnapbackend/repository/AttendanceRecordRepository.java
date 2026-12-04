package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * [REPOSITORIO - TABLA attendance_records] Acceso a los registros de fichaje mediante Spring Data JPA.
 *
 * Llamado por: AttendanceService para comprobar idempotencia (findByCompanyIdAndClientRequestId)
 * y para guardar el fichaje en PostgreSQL (saveAndFlush).
 */
public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    Optional<AttendanceRecord> findByCompanyIdAndClientRequestId(UUID companyId, String clientRequestId);
}
