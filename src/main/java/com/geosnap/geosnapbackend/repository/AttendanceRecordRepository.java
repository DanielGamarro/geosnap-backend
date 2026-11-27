package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    Optional<AttendanceRecord> findByCompanyIdAndClientRequestId(UUID companyId, String clientRequestId);
}
