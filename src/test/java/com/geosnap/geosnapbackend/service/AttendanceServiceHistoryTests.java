package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.AttendanceHistoryResponse;
import com.geosnap.geosnapbackend.entity.AttendanceRecord;
import com.geosnap.geosnapbackend.entity.AttendanceStatus;
import com.geosnap.geosnapbackend.entity.AttendanceType;
import com.geosnap.geosnapbackend.entity.Company;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.AttendanceAuditEventRepository;
import com.geosnap.geosnapbackend.repository.AttendanceRecordRepository;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.repository.WorkLocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios para la consulta paginada de historial (GET /api/v1/attendance).
 * Usan mocks de los repositorios para probar la lógica de AttendanceService de forma rápida y aislada.
 */
class AttendanceServiceHistoryTests {

    private UserRepository userRepository;
    private CompanyRepository companyRepository;
    private CompanyMembershipRepository membershipRepository;
    private WorkLocationRepository workLocationRepository;
    private AttendanceRecordRepository attendanceRecordRepository;
    private AttendanceService attendanceService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        companyRepository = mock(CompanyRepository.class);
        membershipRepository = mock(CompanyMembershipRepository.class);
        workLocationRepository = mock(WorkLocationRepository.class);
        attendanceRecordRepository = mock(AttendanceRecordRepository.class);
        attendanceService = new AttendanceService(
                userRepository,
                companyRepository,
                membershipRepository,
                workLocationRepository,
                attendanceRecordRepository,
                mock(AttendanceAuditEventRepository.class),
                new GeofencingService()
        );
    }

    @Test
    void returnsPaginatedAttendanceHistoryForActiveMember() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();

        User activeUser = mock(User.class);
        when(activeUser.isActive()).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("Demo")));
        when(membershipRepository.hasActiveMembership(companyId, userId)).thenReturn(true);

        Instant occurredAt = Instant.parse("2026-12-04T08:30:00Z");
        AttendanceRecord record = AttendanceRecord.create(
                companyId,
                userId,
                locationId,
                AttendanceType.CHECK_IN,
                AttendanceStatus.VALID,
                40.4168,
                -3.7038,
                12,
                5.0,
                false,
                true,
                occurredAt,
                "req-history-1"
        );
        PageRequest pageable = PageRequest.of(0, 20);
        when(attendanceRecordRepository.findByCompanyIdAndUserIdOrderByOccurredAtDesc(companyId, userId, pageable))
                .thenReturn(new PageImpl<>(List.of(record), pageable, 1));

        AttendanceHistoryResponse response = attendanceService.getAttendanceHistory(userId, companyId, 0, 20);

        assertEquals(1, response.items().size());
        assertEquals(0, response.page());
        assertEquals(20, response.size());
        assertEquals(1, response.totalElements());
        assertEquals(1, response.totalPages());
        assertEquals(AttendanceType.CHECK_IN, response.items().getFirst().type());
        assertEquals(AttendanceStatus.VALID, response.items().getFirst().status());
        assertEquals(12, response.items().getFirst().distanceMeters());
        assertEquals(occurredAt, response.items().getFirst().occurredAt());
    }

    @Test
    void rejectsInvalidPaginationParametersWithBadRequest() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        ResponseStatusException negativePage = assertThrows(
                ResponseStatusException.class,
                () -> attendanceService.getAttendanceHistory(userId, companyId, -1, 20)
        );
        assertEquals(HttpStatus.BAD_REQUEST, negativePage.getStatusCode());

        ResponseStatusException tooLargeSize = assertThrows(
                ResponseStatusException.class,
                () -> attendanceService.getAttendanceHistory(userId, companyId, 0, 101)
        );
        assertEquals(HttpStatus.BAD_REQUEST, tooLargeSize.getStatusCode());
    }

    @Test
    void rejectsUserWithoutActiveMembershipWithForbidden() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeUser = mock(User.class);
        when(activeUser.isActive()).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("Demo")));
        when(membershipRepository.hasActiveMembership(companyId, userId)).thenReturn(false);

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> attendanceService.getAttendanceHistory(userId, companyId, 0, 20)
        );
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
    }
}
