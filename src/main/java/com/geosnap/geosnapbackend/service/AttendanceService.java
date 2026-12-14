package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.AttendanceHistoryItem;
import com.geosnap.geosnapbackend.dto.AttendanceHistoryResponse;
import com.geosnap.geosnapbackend.dto.AttendanceRequest;
import com.geosnap.geosnapbackend.dto.AttendanceResponse;
import com.geosnap.geosnapbackend.dto.CompanyAttendanceItem;
import com.geosnap.geosnapbackend.dto.CompanyAttendanceResponse;
import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.entity.WorkLocation;
import com.geosnap.geosnapbackend.repository.AttendanceAuditEventRepository;
import com.geosnap.geosnapbackend.repository.AttendanceRecordRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.repository.WorkLocationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * [FICHAJE - PASO 2] Lógica de negocio principal para registrar un fichaje.
 *
 * Llamado por: AttendanceController.
 * Orden de validaciones dentro de recordAttendance:
 * 1. UserRepository -> verifica que el usuario del JWT exista y esté activo (si no, HTTP 401).
 * 2. CompanyRepository + CompanyMembershipRepository -> verifica empresa y membresía activas (si no, HTTP 403).
 * 3. WorkLocationRepository -> verifica que la ubicación exista, pertenezca a esa empresa y esté activa (si no, HTTP 404).
 * 4. AttendanceRecordRepository -> idempotencia por (companyId, clientRequestId): devuelve el existente o HTTP 409 si cambian datos.
 * 5. GeofencingService -> calcula la distancia Haversine en metros y decide VALID u OUTSIDE_RADIUS.
 * 6. AttendanceRecordRepository -> guarda el registro en PostgreSQL y devuelve AttendanceResponse.
 */
@Service
public class AttendanceService {

    // Límite máximo de elementos por página para evitar consultas demasiado grandes en GET /api/v1/attendance.
    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final WorkLocationRepository workLocationRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final AttendanceAuditEventRepository auditEventRepository;
    private final GeofencingService geofencingService;

    public AttendanceService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMembershipRepository membershipRepository,
            WorkLocationRepository workLocationRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            AttendanceAuditEventRepository auditEventRepository,
            GeofencingService geofencingService) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.membershipRepository = membershipRepository;
        this.workLocationRepository = workLocationRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.auditEventRepository = auditEventRepository;
        this.geofencingService = geofencingService;
    }

    @Transactional
    public AttendanceResponse recordAttendance(UUID userId, AttendanceRequest request) {
        User user = requireActiveUserAndMembership(userId, request.companyId());

        WorkLocation location = workLocationRepository
                .findByIdAndCompanyIdAndActiveTrue(request.workLocationId(), request.companyId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active work location not found for this company."
                ));

        return attendanceRecordRepository.findByCompanyIdAndClientRequestId(
                        request.companyId(),
                        request.clientRequestId())
                .map(existing -> existingOrConflict(existing, userId, request))
                .orElseGet(() -> createRecord(user, location, request));
    }

    /**
     * [CONSULTA DE FICHAJES - PASO 2] Devuelve el historial paginado de fichajes del empleado autenticado.
     *
     * Llamado por: AttendanceController (GET /api/v1/attendance).
     * Usa @Transactional(readOnly = true) porque aquí solo leemos de PostgreSQL, no modificamos datos.
     */
    @Transactional(readOnly = true)
    public AttendanceHistoryResponse getAttendanceHistory(UUID userId, UUID companyId, int page, int size) {
        // 1. Validamos que los parámetros de paginación tengan sentido (si no -> HTTP 400 Bad Request).
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be >= 0 and size must be between 1 and " + MAX_PAGE_SIZE + "."
            );
        }

        // 2. Comprobamos que el usuario del JWT esté activo (401) y pertenezca activamente a la empresa (403).
        requireActiveUserAndMembership(userId, companyId);

        // 3. Consultamos PostgreSQL pidiendo la página solicitada ordenada del fichaje más reciente al más antiguo.
        Page<AttendanceRecord> recordsPage = attendanceRecordRepository
                .findByCompanyIdAndUserIdOrderByOccurredAtDesc(companyId, userId, PageRequest.of(page, size));

        // 4. Convertimos cada entidad AttendanceRecord en un DTO AttendanceHistoryItem para la respuesta JSON.
        List<AttendanceHistoryItem> items = recordsPage.getContent().stream()
                .map(this::toHistoryItem)
                .toList();

        return new AttendanceHistoryResponse(
                items,
                recordsPage.getNumber(),
                recordsPage.getSize(),
                recordsPage.getTotalElements(),
                recordsPage.getTotalPages()
        );
    }

    /**
     * [SUPERVISIÓN - PASO 2] Devuelve los fichajes paginados de toda una empresa (con filtro opcional por status).
     *
     * Llamado por: AdminAttendanceController (GET /api/v1/admin/companies/{companyId}/attendance).
     * Seguridad multi-empresa: solo permite acceso a usuarios activos con rol SUPERVISOR, COMPANY_ADMIN
     * o SYSTEM_ADMIN precisamente en ese companyId (un EMPLOYEE o un supervisor de otra empresa recibe HTTP 403).
     */
    @Transactional(readOnly = true)
    public CompanyAttendanceResponse getCompanyAttendance(
            UUID actorUserId,
            UUID companyId,
            AttendanceStatus status,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be >= 0 and size must be between 1 and " + MAX_PAGE_SIZE + "."
            );
        }

        userRepository.findById(actorUserId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown."));

        if (companyRepository.findByIdAndActiveTrue(companyId).isEmpty()
                || !membershipRepository.hasActiveSupervisorOrAdminRole(companyId, actorUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Supervisor or admin role for this company is required."
            );
        }

        PageRequest pageable = PageRequest.of(page, size);
        Page<AttendanceRecord> recordsPage = status == null
                ? attendanceRecordRepository.findByCompanyIdOrderByOccurredAtDesc(companyId, pageable)
                : attendanceRecordRepository.findByCompanyIdAndStatusOrderByOccurredAtDesc(companyId, status, pageable);

        List<CompanyAttendanceItem> items = recordsPage.getContent().stream()
                .map(this::toCompanyAttendanceItem)
                .toList();

        return new CompanyAttendanceResponse(
                items,
                recordsPage.getNumber(),
                recordsPage.getSize(),
                recordsPage.getTotalElements(),
                recordsPage.getTotalPages()
        );
    }

    // Regla compartida entre POST y GET: el usuario debe existir y estar activo (401),
    // y la empresa + membresía del usuario en esa empresa deben estar activas (403).
    private User requireActiveUserAndMembership(UUID userId, UUID companyId) {
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown."));

        if (companyRepository.findByIdAndActiveTrue(companyId).isEmpty()
                || !membershipRepository.hasActiveMembership(companyId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No active membership for this company.");
        }
        return user;
    }

    private AttendanceResponse existingOrConflict(
            AttendanceRecord existing,
            UUID userId,
            AttendanceRequest request) {
        boolean identicalRequest = existing.getUserId().equals(userId)
                && existing.getWorkLocationId().equals(request.workLocationId())
                && existing.getType() == request.type()
                && existing.getLatitude() == request.latitude()
                && existing.getLongitude() == request.longitude()
                && existing.getOccurredAt().equals(request.occurredAt())
                && java.util.Objects.equals(existing.getAccuracyMeters(), request.accuracyMeters())
                && java.util.Objects.equals(existing.getMockLocationDetected(), request.mockLocationDetected())
                && java.util.Objects.equals(existing.getCameraCaptureValid(), request.cameraCaptureValid());
        if (!identicalRequest) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "clientRequestId was already used with different attendance data."
            );
        }
        return toResponse(existing);
    }

    private AttendanceResponse createRecord(User user, WorkLocation location, AttendanceRequest request) {
        double distance = geofencingService.calculateDistanceInMeters(
                request.latitude(),
                request.longitude(),
                location.getLatitude(),
                location.getLongitude()
        );
        int roundedDistance = (int) Math.round(distance);
        AttendanceStatus status = evaluateStatus(distance, location.getRadiusMeters(), request);
        AttendanceRecord record = AttendanceRecord.create(
                request.companyId(),
                user.getId(),
                location.getId(),
                request.type(),
                status,
                request.latitude(),
                request.longitude(),
                roundedDistance,
                request.accuracyMeters(),
                request.mockLocationDetected(),
                request.cameraCaptureValid(),
                request.occurredAt(),
                request.clientRequestId()
        );
        try {
            AttendanceRecord saved = attendanceRecordRepository.saveAndFlush(record);
            // Registramos las 3 trazas de auditoría dentro de la misma @Transactional:
            // si algo fallara aquí, PostgreSQL deshace también el guardado del fichaje (rollback).
            recordAuditEvents(saved, location.getRadiusMeters(), distance <= location.getRadiusMeters(), request);
            return toResponse(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Attendance request conflicts with an existing record. Retry with the same clientRequestId.",
                    exception
            );
        }
    }

    // Orden de prioridad antifraude + geofence:
    // 1. Si el móvil detectó ubicación simulada (mockLocationDetected == true) -> MOCK_LOCATION (HTTP 422).
    // 2. Si falló la captura de cámara en tiempo real (cameraCaptureValid == false) -> INVALID_CAPTURE (HTTP 422).
    // 3. Si la distancia supera el radio permitido -> OUTSIDE_RADIUS (HTTP 422).
    // 4. Si pasa todo -> VALID (HTTP 201).
    private AttendanceStatus evaluateStatus(double distance, int radiusMeters, AttendanceRequest request) {
        if (Boolean.TRUE.equals(request.mockLocationDetected())) {
            return AttendanceStatus.MOCK_LOCATION;
        }
        if (Boolean.FALSE.equals(request.cameraCaptureValid())) {
            return AttendanceStatus.INVALID_CAPTURE;
        }
        return distance <= radiusMeters ? AttendanceStatus.VALID : AttendanceStatus.OUTSIDE_RADIUS;
    }

    // Guarda una fila en attendance_audit_events por cada comprobación realizada al fichaje.
    private void recordAuditEvents(
            AttendanceRecord saved,
            int radiusMeters,
            boolean geofencePassed,
            AttendanceRequest request) {
        boolean mockLocationPassed = !Boolean.TRUE.equals(request.mockLocationDetected());
        boolean realTimeCapturePassed = !Boolean.FALSE.equals(request.cameraCaptureValid());

        auditEventRepository.recordEvent(
                saved.getId(),
                saved.getUserId(),
                "GEOFENCE_CHECK",
                geofencePassed,
                "{\"distanceMeters\":" + saved.getDistanceMeters() + ",\"radiusMeters\":" + radiusMeters + "}"
        );
        auditEventRepository.recordEvent(
                saved.getId(),
                saved.getUserId(),
                "MOCK_LOCATION_CHECK",
                mockLocationPassed,
                "{\"mockLocationDetected\":" + request.mockLocationDetected() + "}"
        );
        auditEventRepository.recordEvent(
                saved.getId(),
                saved.getUserId(),
                "REAL_TIME_CAPTURE_CHECK",
                realTimeCapturePassed,
                "{\"cameraCaptureValid\":" + request.cameraCaptureValid() + "}"
        );
    }

    private AttendanceResponse toResponse(AttendanceRecord record) {
        return new AttendanceResponse(
                record.getId(),
                record.getStatus(),
                record.getDistanceMeters(),
                record.getRecordedAt()
        );
    }

    private AttendanceHistoryItem toHistoryItem(AttendanceRecord record) {
        return new AttendanceHistoryItem(
                record.getId(),
                record.getWorkLocationId(),
                record.getType(),
                record.getStatus(),
                record.getDistanceMeters(),
                record.getOccurredAt(),
                record.getRecordedAt()
        );
    }

    private CompanyAttendanceItem toCompanyAttendanceItem(AttendanceRecord record) {
        return new CompanyAttendanceItem(
                record.getId(),
                record.getUserId(),
                record.getWorkLocationId(),
                record.getType(),
                record.getStatus(),
                record.getDistanceMeters(),
                record.getMockLocationDetected(),
                record.getCameraCaptureValid(),
                record.getOccurredAt(),
                record.getRecordedAt()
        );
    }
}
