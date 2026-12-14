package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.entity.AttendanceType;

import java.time.Instant;
import java.util.UUID;

/**
 * [SUPERVISIÓN - DTO DE ELEMENTO] Molde de cada fichaje en la vista de empresa (GET /api/v1/admin/companies/{companyId}/attendance).
 *
 * A diferencia de AttendanceHistoryItem (historial propio del empleado), aquí SÍ incluimos userId
 * y las señales antifraude (mockLocationDetected, cameraCaptureValid) para que el supervisor sepa
 * qué empleado fichó y por qué un fichaje fue marcado como sospechoso.
 */
public record CompanyAttendanceItem(
        UUID attendanceId,
        UUID userId,
        UUID workLocationId,
        AttendanceType type,
        AttendanceStatus status,
        Integer distanceMeters,
        Boolean mockLocationDetected,
        Boolean cameraCaptureValid,
        Instant occurredAt,
        Instant recordedAt
) {
}
