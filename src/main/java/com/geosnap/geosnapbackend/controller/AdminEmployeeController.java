package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.CreateEmployeeRequest;
import com.geosnap.geosnapbackend.dto.EmployeeResponse;
import com.geosnap.geosnapbackend.service.AdminEmployeeService;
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
 * [ADMIN - PASO 1] Controlador REST para dar de alta empleados en una empresa (solo COMPANY_ADMIN / SYSTEM_ADMIN).
 *
 * Flujo: SecurityConfiguration + JwtDecoder -> AdminEmployeeController -> AdminEmployeeService
 *        -> UserRepository + CompanyMembershipRepository -> PostgreSQL.
 */
@RestController
@RequestMapping("/api/v1/admin/companies/{companyId}/employees")
public class AdminEmployeeController {

    private final AdminEmployeeService adminEmployeeService;

    public AdminEmployeeController(AdminEmployeeService adminEmployeeService) {
        this.adminEmployeeService = adminEmployeeService;
    }

    // Endpoint: POST /api/v1/admin/companies/{companyId}/employees -> HTTP 201 Created, 403 Forbidden o 409 Conflict.
    @PostMapping
    public ResponseEntity<EmployeeResponse> createEmployee(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID companyId,
            @Valid @RequestBody CreateEmployeeRequest request) {
        EmployeeResponse created = adminEmployeeService.createEmployee(
                UUID.fromString(jwt.getSubject()),
                companyId,
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
