package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.AttendanceRequest;
import com.geosnap.geosnapbackend.dto.AttendanceResponse;
import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.entity.WorkLocation;
import com.geosnap.geosnapbackend.repository.AttendanceRecordRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.repository.WorkLocationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final WorkLocationRepository workLocationRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final GeofencingService geofencingService;

    public AttendanceService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMembershipRepository membershipRepository,
            WorkLocationRepository workLocationRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            GeofencingService geofencingService) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.membershipRepository = membershipRepository;
        this.workLocationRepository = workLocationRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.geofencingService = geofencingService;
    }

    @Transactional
    public AttendanceResponse recordAttendance(UUID userId, AttendanceRequest request) {
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown."));

        if (companyRepository.findByIdAndActiveTrue(request.companyId()).isEmpty()
                || !membershipRepository.hasActiveMembership(request.companyId(), userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No active membership for this company.");
        }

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
                && java.util.Objects.equals(existing.getAccuracyMeters(), request.accuracyMeters());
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
        AttendanceStatus status = distance <= location.getRadiusMeters()
                ? AttendanceStatus.VALID
                : AttendanceStatus.OUTSIDE_RADIUS;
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
                request.occurredAt(),
                request.clientRequestId()
        );
        try {
            return toResponse(attendanceRecordRepository.saveAndFlush(record));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Attendance request conflicts with an existing record. Retry with the same clientRequestId.",
                    exception
            );
        }
    }

    private AttendanceResponse toResponse(AttendanceRecord record) {
        return new AttendanceResponse(
                record.getId(),
                record.getStatus(),
                record.getDistanceMeters(),
                record.getRecordedAt()
        );
    }
}
