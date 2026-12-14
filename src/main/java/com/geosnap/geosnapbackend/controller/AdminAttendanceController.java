package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.CompanyAttendanceResponse;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.service.AttendanceService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * [SUPERVISIÓN - PASO 1] Controlador REST para consultar todos los fichajes de una empresa.
 *
 * Accesible solo para SUPERVISOR, COMPANY_ADMIN o SYSTEM_ADMIN de esa empresa concreta (si no -> HTTP 403).
 * El filtro ?status=... es opcional: si no se envía, devuelve todos los fichajes paginados.
 */
@RestController
@RequestMapping("/api/v1/admin/companies/{companyId}/attendance")
public class AdminAttendanceController {

    private final AttendanceService attendanceService;

    public AdminAttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    // Endpoint: GET /api/v1/admin/companies/{companyId}/attendance?status=MOCK_LOCATION&page=0&size=20
    @GetMapping
    public CompanyAttendanceResponse getCompanyAttendance(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID companyId,
            @RequestParam(required = false) AttendanceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return attendanceService.getCompanyAttendance(
                UUID.fromString(jwt.getSubject()),
                companyId,
                status,
                page,
                size
        );
    }
}
