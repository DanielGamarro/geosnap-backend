package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.CompanyAttendanceResponse;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios para la vista de fichajes de empresa (GET /api/v1/admin/companies/{companyId}/attendance):
 * - Supervisor/Admin ve todos los fichajes con userId incluido cuando no se pasa status.
 * - Supervisor/Admin puede filtrar opcionalmente por status (ej. MOCK_LOCATION).
 * - Un EMPLOYEE (o supervisor de otra empresa) recibe HTTP 403 Forbidden.
 */
class AttendanceServiceCompanyViewTests {

    private UserRepository userRepository;
    private CompanyRepository companyRepository;
    private CompanyMembershipRepository membershipRepository;
    private AttendanceRecordRepository attendanceRecordRepository;
    private AttendanceService attendanceService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        companyRepository = mock(CompanyRepository.class);
        membershipRepository = mock(CompanyMembershipRepository.class);
        attendanceRecordRepository = mock(AttendanceRecordRepository.class);
        attendanceService = new AttendanceService(
                userRepository,
                companyRepository,
                membershipRepository,
                mock(WorkLocationRepository.class),
                attendanceRecordRepository,
                mock(AttendanceAuditEventRepository.class),
                new GeofencingService()
        );
    }

    @Test
    void returnsAllCompanyAttendanceIncludingUserIdWhenStatusFilterIsNull() {
        UUID supervisorId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();

        User supervisor = mock(User.class);
        when(supervisor.isActive()).thenReturn(true);
        when(userRepository.findById(supervisorId)).thenReturn(Optional.of(supervisor));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("Demo")));
        when(membershipRepository.hasActiveSupervisorOrAdminRole(companyId, supervisorId)).thenReturn(true);

        AttendanceRecord record = AttendanceRecord.create(
                companyId, employeeId, locationId,
                AttendanceType.CHECK_IN, AttendanceStatus.VALID,
                40.4168, -3.7038, 10, 5.0, false, true,
                Instant.parse("2026-12-14T08:00:00Z"), "req-company-1"
        );
        PageRequest pageable = PageRequest.of(0, 20);
        when(attendanceRecordRepository.findByCompanyIdOrderByOccurredAtDesc(companyId, pageable))
                .thenReturn(new PageImpl<>(List.of(record), pageable, 1));

        CompanyAttendanceResponse response = attendanceService.getCompanyAttendance(supervisorId, companyId, null, 0, 20);

        assertEquals(1, response.items().size());
        assertEquals(employeeId, response.items().getFirst().userId());
        assertEquals(AttendanceStatus.VALID, response.items().getFirst().status());
    }

    @Test
    void filtersCompanyAttendanceByStatusWhenProvided() {
        UUID adminId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();

        User admin = mock(User.class);
        when(admin.isActive()).thenReturn(true);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("Demo")));
        when(membershipRepository.hasActiveSupervisorOrAdminRole(companyId, adminId)).thenReturn(true);

        AttendanceRecord suspicious = AttendanceRecord.create(
                companyId, employeeId, locationId,
                AttendanceType.CHECK_IN, AttendanceStatus.MOCK_LOCATION,
                40.4168, -3.7038, 0, 5.0, true, true,
                Instant.parse("2026-12-14T08:15:00Z"), "req-company-mock"
        );
        PageRequest pageable = PageRequest.of(0, 20);
        when(attendanceRecordRepository.findByCompanyIdAndStatusOrderByOccurredAtDesc(
                companyId, AttendanceStatus.MOCK_LOCATION, pageable))
                .thenReturn(new PageImpl<>(List.of(suspicious), pageable, 1));

        CompanyAttendanceResponse response = attendanceService.getCompanyAttendance(
                adminId, companyId, AttendanceStatus.MOCK_LOCATION, 0, 20);

        assertEquals(1, response.items().size());
        assertEquals(AttendanceStatus.MOCK_LOCATION, response.items().getFirst().status());
        assertEquals(Boolean.TRUE, response.items().getFirst().mockLocationDetected());
    }

    @Test
    void rejectsEmployeeOrOtherCompanySupervisorWithForbidden() {
        UUID employeeId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User employee = mock(User.class);
        when(employee.isActive()).thenReturn(true);
        when(userRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("Demo")));
        when(membershipRepository.hasActiveSupervisorOrAdminRole(companyId, employeeId)).thenReturn(false);

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> attendanceService.getCompanyAttendance(employeeId, companyId, null, 0, 20)
        );
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(attendanceRecordRepository, never()).findByCompanyIdOrderByOccurredAtDesc(companyId, PageRequest.of(0, 20));
    }
}
