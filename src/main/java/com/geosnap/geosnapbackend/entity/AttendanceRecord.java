package com.geosnap.geosnapbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * [ENTIDAD - TABLA attendance_records] Representa un fichaje guardado en PostgreSQL (tanto VALID como OUTSIDE_RADIUS).
 *
 * Creada por: AttendanceService (mediante AttendanceRecord.create(...)) y persistida con AttendanceRecordRepository.
 * clientRequestId + companyId tienen restricción UNIQUE en BD para garantizar idempotencia en reintentos del móvil.
 */
@Entity
@Table(name = "attendance_records")
public class AttendanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "work_location_id", nullable = false)
    private UUID workLocationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private AttendanceType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AttendanceStatus status;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "distance_meters")
    private Integer distanceMeters;

    @Column(name = "accuracy_meters")
    private Double accuracyMeters;

    // Columnas antifraude (ya definidas en V2__create_geosnap_domain_schema.sql).
    @Column(name = "mock_location_detected")
    private Boolean mockLocationDetected;

    @Column(name = "camera_capture_valid")
    private Boolean cameraCaptureValid;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "client_request_id", nullable = false, length = 100)
    private String clientRequestId;

    protected AttendanceRecord() {
    }

    public static AttendanceRecord create(
            UUID companyId,
            UUID userId,
            UUID workLocationId,
            AttendanceType type,
            AttendanceStatus status,
            double latitude,
            double longitude,
            int distanceMeters,
            Double accuracyMeters,
            Boolean mockLocationDetected,
            Boolean cameraCaptureValid,
            Instant occurredAt,
            String clientRequestId) {
        AttendanceRecord record = new AttendanceRecord();
        record.companyId = companyId;
        record.userId = userId;
        record.workLocationId = workLocationId;
        record.type = type;
        record.status = status;
        record.latitude = latitude;
        record.longitude = longitude;
        record.distanceMeters = distanceMeters;
        record.accuracyMeters = accuracyMeters;
        record.mockLocationDetected = mockLocationDetected;
        record.cameraCaptureValid = cameraCaptureValid;
        record.occurredAt = occurredAt;
        record.recordedAt = Instant.now();
        record.clientRequestId = clientRequestId;
        return record;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getWorkLocationId() {
        return workLocationId;
    }

    public AttendanceType getType() {
        return type;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public Integer getDistanceMeters() {
        return distanceMeters;
    }

    public Double getAccuracyMeters() {
        return accuracyMeters;
    }

    public Boolean getMockLocationDetected() {
        return mockLocationDetected;
    }

    public Boolean getCameraCaptureValid() {
        return cameraCaptureValid;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public String getClientRequestId() {
        return clientRequestId;
    }
}
