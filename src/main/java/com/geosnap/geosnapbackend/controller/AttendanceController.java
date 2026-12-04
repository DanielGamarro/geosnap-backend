package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.AttendanceHistoryResponse;
import com.geosnap.geosnapbackend.dto.AttendanceRequest;
import com.geosnap.geosnapbackend.dto.AttendanceResponse;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * [FICHAJE - PASO 1] Controlador REST que recibe los fichajes desde el móvil.
 *
 * Flujo: SecurityConfiguration + JwtDecoder (verifica JWT) -> AttendanceController
 *        -> AttendanceService -> Repositories + GeofencingService -> PostgreSQL.
 *
 * Seguridad clave: el userId NUNCA viene en el JSON; se extrae del JWT ya verificado (@AuthenticationPrincipal).
 */
@RestController
@RequestMapping("/api/v1/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    // Endpoint: POST /api/v1/attendance (requiere cabecera Authorization: Bearer <token>).
    @PostMapping
    public ResponseEntity<AttendanceResponse> recordAttendance(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AttendanceRequest request) {
        // Saca el UUID del empleado del campo 'subject' del JWT verificado y delega en AttendanceService.
        AttendanceResponse response = attendanceService.recordAttendance(
                UUID.fromString(jwt.getSubject()),
                request
        );
        // HTTP 201 Created si está dentro del radio (VALID); HTTP 422 si se guardó como OUTSIDE_RADIUS.
        int httpStatus = response.status() == AttendanceStatus.VALID ? 201 : 422;
        return ResponseEntity.status(httpStatus).body(response);
    }

    // [CONSULTA DE FICHAJES - PASO 1] Endpoint: GET /api/v1/attendance?companyId=<uuid>&page=0&size=20
    // Requiere cabecera Authorization: Bearer <token>. El userId se obtiene siempre del JWT verificado.
    @GetMapping
    public AttendanceHistoryResponse getAttendanceHistory(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam UUID companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return attendanceService.getAttendanceHistory(
                UUID.fromString(jwt.getSubject()),
                companyId,
                page,
                size
        );
    }
}