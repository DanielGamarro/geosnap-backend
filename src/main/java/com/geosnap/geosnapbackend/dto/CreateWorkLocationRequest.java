package com.geosnap.geosnapbackend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * [ADMIN - DTO DE ENTRADA] Molde del JSON para crear una nueva ubicación laboral (oficina).
 *
 * Validado automáticamente con @Valid antes de llegar al servicio:
 * - name: nombre visible de la sede (máximo 150 caracteres, igual que en PostgreSQL).
 * - latitude: entre -90.0 y 90.0 (sur negativo, norte positivo).
 * - longitude: entre -180.0 y 180.0 (oeste negativo, este positivo).
 * - radiusMeters: entre 1 y 100000 metros (mismo rango que el CHECK de V2 en PostgreSQL).
 */
public record CreateWorkLocationRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @NotNull @Min(1) @Max(100000) Integer radiusMeters
) {
}
