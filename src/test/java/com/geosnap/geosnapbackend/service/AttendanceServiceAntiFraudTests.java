package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.AttendanceRequest;
import com.geosnap.geosnapbackend.dto.AttendanceResponse;
import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.entity.AttendanceType;
import com.geosnap.geosnapbackend.entity.Company;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.entity.WorkLocation;
import com.geosnap.geosnapbackend.repository.AttendanceAuditEventRepository;
import com.geosnap.geosnapbackend.repository.AttendanceRecordRepository;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.repository.WorkLocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de las reglas antifraude en AttendanceService:
 * comprueban que mockLocationDetected y cameraCaptureValid prevalecen incluso si el móvil está dentro del radio.
 */
class AttendanceServiceAntiFraudTests {

    private UUID userId;
    private UUID companyId;
    private UUID locationId;
    private AttendanceAuditEventRepository auditEventRepository;
    private AttendanceService attendanceService;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        companyId = UUID.randomUUID();
        locationId = UUID.randomUUID();

        UserRepository userRepository = mock(UserRepository.class);
        CompanyRepository companyRepository = mock(CompanyRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
        WorkLocationRepository workLocationRepository = mock(WorkLocationRepository.class);
        AttendanceRecordRepository attendanceRecordRepository = mock(AttendanceRecordRepository.class);
        auditEventRepository = mock(AttendanceAuditEventRepository.class);

        User activeUser = mock(User.class);
        when(activeUser.getId()).thenReturn(userId);
        when(activeUser.isActive()).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("Demo")));
        when(membershipRepository.hasActiveMembership(companyId, userId)).thenReturn(true);

        WorkLocation location = mock(WorkLocation.class);
        when(location.getId()).thenReturn(locationId);
        when(location.getLatitude()).thenReturn(40.4168);
        when(location.getLongitude()).thenReturn(-3.7038);
        when(location.getRadiusMeters()).thenReturn(100);
        when(workLocationRepository.findByIdAndCompanyIdAndActiveTrue(locationId, companyId))
                .thenReturn(Optional.of(location));

        when(attendanceRecordRepository.findByCompanyIdAndClientRequestId(any(), any()))
                .thenReturn(Optional.empty());
        when(attendanceRecordRepository.saveAndFlush(any(AttendanceRecord.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        attendanceService = new AttendanceService(
                userRepository,
                companyRepository,
                membershipRepository,
                workLocationRepository,
                attendanceRecordRepository,
                auditEventRepository,
                new GeofencingService()
        );
    }

    @Test
    void marksAttendanceAsMockLocationEvenWhenInsideRadius() {
        AttendanceRequest request = new AttendanceRequest(
                companyId,
                locationId,
                "req-mock-1",
                AttendanceType.CHECK_IN,
                Instant.parse("2026-12-04T09:00:00Z"),
                40.4168,
                -3.7038,
                5.0,
                true,
                true
        );

        AttendanceResponse response = attendanceService.recordAttendance(userId, request);

        assertEquals(AttendanceStatus.MOCK_LOCATION, response.status());
        assertEquals(0, response.distanceMeters());
        // Comprueba que se registraron las 3 trazas de auditoría con passed=false en MOCK_LOCATION_CHECK.
        verify(auditEventRepository).recordEvent(any(), eq(userId), eq("GEOFENCE_CHECK"), eq(true), anyString());
        verify(auditEventRepository).recordEvent(any(), eq(userId), eq("MOCK_LOCATION_CHECK"), eq(false), anyString());
        verify(auditEventRepository).recordEvent(any(), eq(userId), eq("REAL_TIME_CAPTURE_CHECK"), eq(true), anyString());
    }

    @Test
    void marksAttendanceAsInvalidCaptureWhenCameraValidationFails() {
        AttendanceRequest request = new AttendanceRequest(
                companyId,
                locationId,
                "req-capture-1",
                AttendanceType.CHECK_IN,
                Instant.parse("2026-12-04T09:05:00Z"),
                40.4168,
                -3.7038,
                5.0,
                false,
                false
        );

        AttendanceResponse response = attendanceService.recordAttendance(userId, request);

        assertEquals(AttendanceStatus.INVALID_CAPTURE, response.status());
    }

    @Test
    void marksAttendanceAsValidWhenInsideRadiusAndAntiFraudChecksPass() {
        AttendanceRequest request = new AttendanceRequest(
                companyId,
                locationId,
                "req-valid-1",
                AttendanceType.CHECK_IN,
                Instant.parse("2026-12-04T09:10:00Z"),
                40.4168,
                -3.7038,
                5.0,
                false,
                true
        );

        AttendanceResponse response = attendanceService.recordAttendance(userId, request);

        assertEquals(AttendanceStatus.VALID, response.status());
    }
}
