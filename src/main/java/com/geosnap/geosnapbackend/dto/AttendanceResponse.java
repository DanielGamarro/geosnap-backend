package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.AttendanceStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * [FICHAJE - DTO DE SALIDA] Molde del JSON que devuelve POST /api/v1/attendance.
 *
 * Incluye el ID del fichaje guardado, su estado (VALID u OUTSIDE_RADIUS), la distancia calculada
 * en metros y la fecha/hora en que el servidor lo registró (recordedAt).
 */
public record AttendanceResponse(
        UUID attendanceId,
        AttendanceStatus status,
        long distanceMeters,
        Instant recordedAt
) {
}
