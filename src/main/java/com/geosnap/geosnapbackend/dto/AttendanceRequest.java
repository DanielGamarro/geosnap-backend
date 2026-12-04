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

/**
 * [FICHAJE - DTO DE ENTRADA] Molde del JSON que envía el móvil a POST /api/v1/attendance.
 *
 * Validado automáticamente por @Valid en AttendanceController antes de llamar a AttendanceService.
 * No incluye userId a propósito: la identidad del empleado siempre se obtiene del JWT verificado.
 * clientRequestId sirve para idempotencia (evitar duplicados cuando el móvil reintenta sincronizar).
 * mockLocationDetected y cameraCaptureValid son opcionales (Boolean) y alimentan las reglas antifraude.
 */
public record AttendanceRequest(
        @NotNull UUID companyId,
        @NotNull UUID workLocationId,
        @NotBlank @Size(max = 100) String clientRequestId,
        @NotNull AttendanceType type,
        @NotNull Instant occurredAt,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @PositiveOrZero Double accuracyMeters,
        Boolean mockLocationDetected,
        Boolean cameraCaptureValid
) {
}
