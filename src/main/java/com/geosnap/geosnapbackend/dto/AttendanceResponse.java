package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.AttendanceStatus;

import java.time.Instant;
import java.util.UUID;

public record AttendanceResponse(
        UUID attendanceId,
        AttendanceStatus status,
        long distanceMeters,
        Instant recordedAt
) {
}
