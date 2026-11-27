package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.AttendanceType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record AttendanceRequest(
        @NotNull UUID companyId,
        @NotNull UUID workLocationId,
        @NotBlank @Size(max = 100) String clientRequestId,
        @NotNull AttendanceType type,
        @NotNull Instant occurredAt,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @PositiveOrZero Double accuracyMeters
) {
}
