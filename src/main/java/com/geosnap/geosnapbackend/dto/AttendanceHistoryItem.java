package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.entity.AttendanceType;

import java.time.Instant;
import java.util.UUID;

/**
 * [CONSULTA DE FICHAJES - DTO DE ELEMENTO] Molde de cada fichaje dentro del historial.
 *
 * Lo construye AttendanceService a partir de cada AttendanceRecord leído de PostgreSQL
 * para exponer solo los campos necesarios al móvil (sin exponer la entidad completa).
 */
public record AttendanceHistoryItem(
        UUID attendanceId,
        UUID workLocationId,
        AttendanceType type,
        AttendanceStatus status,
        Integer distanceMeters,
        Instant occurredAt,
        Instant recordedAt
) {
}
