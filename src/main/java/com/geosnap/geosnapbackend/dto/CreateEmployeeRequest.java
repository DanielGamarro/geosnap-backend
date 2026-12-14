package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.CompanyRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * [ADMIN - DTO DE ENTRADA] Molde del JSON para dar de alta un nuevo empleado en una empresa.
 *
 * Validado automáticamente con @Valid antes de llegar a AdminEmployeeService:
 * - password: entre 8 y 72 caracteres (mínimo seguro y límite de BCrypt).
 * - role: solo valores válidos del enum CompanyRole.
 */
public record CreateEmployeeRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull CompanyRole role
) {
}
