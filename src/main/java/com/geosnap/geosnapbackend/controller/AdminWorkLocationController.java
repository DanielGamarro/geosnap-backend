package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.CreateWorkLocationRequest;
import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import com.geosnap.geosnapbackend.service.WorkLocationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * [ADMIN - PASO 1] Controlador REST para gestionar ubicaciones laborales (solo COMPANY_ADMIN / SYSTEM_ADMIN).
 *
 * Flujo: SecurityConfiguration + JwtDecoder (verifica JWT) -> AdminWorkLocationController
 *        -> WorkLocationService (comprueba rol admin -> 403 si es EMPLOYEE) -> WorkLocationRepository -> PostgreSQL.
 *
 * @PathVariable extrae el {companyId} directamente de la ruta URL.
 */
@RestController
@RequestMapping("/api/v1/admin/companies/{companyId}/work-locations")
public class AdminWorkLocationController {

    private final WorkLocationService workLocationService;

    public AdminWorkLocationController(WorkLocationService workLocationService) {
        this.workLocationService = workLocationService;
    }

    // Endpoint: POST /api/v1/admin/companies/{companyId}/work-locations -> HTTP 201 Created o HTTP 403 Forbidden.
    @PostMapping
    public ResponseEntity<WorkLocationSummary> createWorkLocation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID companyId,
            @Valid @RequestBody CreateWorkLocationRequest request) {
        WorkLocationSummary created = workLocationService.createWorkLocation(
                UUID.fromString(jwt.getSubject()),
                companyId,
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
