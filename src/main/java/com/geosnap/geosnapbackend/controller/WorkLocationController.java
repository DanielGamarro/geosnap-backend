package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import com.geosnap.geosnapbackend.service.WorkLocationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * [UBICACIONES DEL EMPLEADO - PASO 1] Controlador REST para consultar las oficinas asignadas al usuario.
 *
 * Flujo: SecurityConfiguration + JwtDecoder (verifica JWT) -> WorkLocationController
 *        -> WorkLocationService -> UserRepository + CompanyMembershipRepository -> PostgreSQL.
 *
 * Igual que en AttendanceController, el userId se extrae siempre del JWT verificado (@AuthenticationPrincipal).
 */
@RestController
@RequestMapping("/api/v1/work-locations")
public class WorkLocationController {

    private final WorkLocationService workLocationService;

    public WorkLocationController(WorkLocationService workLocationService) {
        this.workLocationService = workLocationService;
    }

    // Endpoint: GET /api/v1/work-locations (requiere cabecera Authorization: Bearer <token>).
    @GetMapping
    public List<WorkLocationSummary> getMyWorkLocations(@AuthenticationPrincipal Jwt jwt) {
        return workLocationService.getActiveWorkLocations(UUID.fromString(jwt.getSubject()));
    }
}
