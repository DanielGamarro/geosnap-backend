package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.CreateWorkLocationRequest;
import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import com.geosnap.geosnapbackend.entity.Company;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.entity.WorkLocation;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.repository.WorkLocationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios para WorkLocationService:
 * - GET /api/v1/work-locations (oficinas asignadas al empleado).
 * - POST /api/v1/admin/companies/{companyId}/work-locations (solo COMPANY_ADMIN / SYSTEM_ADMIN -> 403 si es EMPLOYEE).
 */
class WorkLocationServiceTests {

    @Test
    void returnsAssignedWorkLocationsForActiveUser() {
        UserRepository userRepository = mock(UserRepository.class);
        CompanyRepository companyRepository = mock(CompanyRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
        WorkLocationRepository workLocationRepository = mock(WorkLocationRepository.class);
        UUID userId = UUID.randomUUID();

        User activeUser = mock(User.class);
        when(activeUser.isActive()).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        WorkLocationSummary office = new WorkLocationSummary(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "GeoSnap Demo S.L.",
                "Oficina Central Demo",
                40.4168,
                -3.7038,
                100,
                "EMPLOYEE"
        );
        when(membershipRepository.findActiveWorkLocationsForUser(userId)).thenReturn(List.of(office));

        WorkLocationService service = new WorkLocationService(
                userRepository, companyRepository, membershipRepository, workLocationRepository
        );
        List<WorkLocationSummary> result = service.getActiveWorkLocations(userId);

        assertEquals(1, result.size());
        assertEquals("Oficina Central Demo", result.getFirst().name());
        assertEquals(100, result.getFirst().radiusMeters());
    }

    @Test
    void rejectsInactiveUserWithUnauthorized() {
        UserRepository userRepository = mock(UserRepository.class);
        CompanyRepository companyRepository = mock(CompanyRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
        WorkLocationRepository workLocationRepository = mock(WorkLocationRepository.class);
        UUID userId = UUID.randomUUID();

        User inactiveUser = mock(User.class);
        when(inactiveUser.isActive()).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(inactiveUser));

        WorkLocationService service = new WorkLocationService(
                userRepository, companyRepository, membershipRepository, workLocationRepository
        );
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getActiveWorkLocations(userId)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(membershipRepository, never()).findActiveWorkLocationsForUser(userId);
    }

    @Test
    void createsWorkLocationWhenUserHasActiveAdminRole() {
        UserRepository userRepository = mock(UserRepository.class);
        CompanyRepository companyRepository = mock(CompanyRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
        WorkLocationRepository workLocationRepository = mock(WorkLocationRepository.class);
        UUID adminId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeAdmin = mock(User.class);
        when(activeAdmin.isActive()).thenReturn(true);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(activeAdmin));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("GeoSnap Demo S.L.")));
        when(membershipRepository.findActiveAdminRole(companyId, adminId)).thenReturn(Optional.of("COMPANY_ADMIN"));
        when(workLocationRepository.saveAndFlush(any(WorkLocation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        WorkLocationService service = new WorkLocationService(
                userRepository, companyRepository, membershipRepository, workLocationRepository
        );
        CreateWorkLocationRequest request = new CreateWorkLocationRequest("Sede Norte", 40.4893, -3.6827, 150);

        WorkLocationSummary created = service.createWorkLocation(adminId, companyId, request);

        assertEquals("Sede Norte", created.name());
        assertEquals("GeoSnap Demo S.L.", created.companyName());
        assertEquals(150, created.radiusMeters());
        assertEquals("COMPANY_ADMIN", created.role());
    }

    @Test
    void rejectsNonAdminUserWithForbiddenWhenCreatingWorkLocation() {
        UserRepository userRepository = mock(UserRepository.class);
        CompanyRepository companyRepository = mock(CompanyRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
        WorkLocationRepository workLocationRepository = mock(WorkLocationRepository.class);
        UUID employeeId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeEmployee = mock(User.class);
        when(activeEmployee.isActive()).thenReturn(true);
        when(userRepository.findById(employeeId)).thenReturn(Optional.of(activeEmployee));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("GeoSnap Demo S.L.")));
        when(membershipRepository.findActiveAdminRole(companyId, employeeId)).thenReturn(Optional.empty());

        WorkLocationService service = new WorkLocationService(
                userRepository, companyRepository, membershipRepository, workLocationRepository
        );
        CreateWorkLocationRequest request = new CreateWorkLocationRequest("Sede Ilegal", 40.4168, -3.7038, 100);

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> service.createWorkLocation(employeeId, companyId, request)
        );

        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(workLocationRepository, never()).saveAndFlush(any());
    }
}
