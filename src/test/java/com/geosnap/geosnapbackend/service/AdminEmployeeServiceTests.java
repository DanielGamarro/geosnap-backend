package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.CreateEmployeeRequest;
import com.geosnap.geosnapbackend.dto.EmployeeResponse;
import com.geosnap.geosnapbackend.entity.Company;
import com.geosnap.geosnapbackend.entity.CompanyRole;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de AdminEmployeeService:
 * - Alta válida por COMPANY_ADMIN (hashea contraseña con BCrypt y crea membresía).
 * - Rechazo 403 si llama un EMPLOYEE sin rol admin.
 * - Rechazo 403 si un COMPANY_ADMIN intenta asignar rol SYSTEM_ADMIN (escalada de privilegios).
 * - Rechazo 409 Conflict si el email ya existe.
 */
class AdminEmployeeServiceTests {

    private UserRepository userRepository;
    private CompanyRepository companyRepository;
    private CompanyMembershipRepository membershipRepository;
    private PasswordEncoder passwordEncoder;
    private AdminEmployeeService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        companyRepository = mock(CompanyRepository.class);
        membershipRepository = mock(CompanyMembershipRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        service = new AdminEmployeeService(userRepository, companyRepository, membershipRepository, passwordEncoder);
    }

    @Test
    void createsEmployeeAndMembershipWhenCalledByCompanyAdmin() {
        UUID adminId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeAdmin = mock(User.class);
        when(activeAdmin.isActive()).thenReturn(true);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(activeAdmin));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("GeoSnap Demo S.L.")));
        when(membershipRepository.findActiveAdminRole(companyId, adminId)).thenReturn(Optional.of("COMPANY_ADMIN"));
        when(userRepository.findByEmailIgnoreCase("nuevo@geosnap.local")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("ClaveSegura123!")).thenReturn("$2a$10$hashed");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateEmployeeRequest request = new CreateEmployeeRequest(
                "  Nuevo@GeoSnap.Local ",
                "ClaveSegura123!",
                "Carlos",
                "Lopez",
                CompanyRole.EMPLOYEE
        );

        EmployeeResponse response = service.createEmployee(adminId, companyId, request);

        assertEquals("nuevo@geosnap.local", response.email());
        assertEquals("Carlos", response.firstName());
        assertEquals("Lopez", response.lastName());
        assertEquals(CompanyRole.EMPLOYEE, response.role());
        assertTrue(response.active());
        verify(passwordEncoder).encode("ClaveSegura123!");
        verify(membershipRepository).createMembership(eq(companyId), any(), eq("EMPLOYEE"));
    }

    @Test
    void rejectsNonAdminCallerWithForbidden() {
        UUID employeeId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeEmployee = mock(User.class);
        when(activeEmployee.isActive()).thenReturn(true);
        when(userRepository.findById(employeeId)).thenReturn(Optional.of(activeEmployee));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("GeoSnap Demo S.L.")));
        when(membershipRepository.findActiveAdminRole(companyId, employeeId)).thenReturn(Optional.empty());

        CreateEmployeeRequest request = new CreateEmployeeRequest(
                "otro@geosnap.local", "ClaveSegura123!", "Ana", "Ruiz", CompanyRole.EMPLOYEE
        );

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> service.createEmployee(employeeId, companyId, request)
        );
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void preventsCompanyAdminFromAssigningSystemAdminRole() {
        UUID adminId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeAdmin = mock(User.class);
        when(activeAdmin.isActive()).thenReturn(true);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(activeAdmin));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("GeoSnap Demo S.L.")));
        when(membershipRepository.findActiveAdminRole(companyId, adminId)).thenReturn(Optional.of("COMPANY_ADMIN"));

        CreateEmployeeRequest request = new CreateEmployeeRequest(
                "super@geosnap.local", "ClaveSegura123!", "Root", "Admin", CompanyRole.SYSTEM_ADMIN
        );

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> service.createEmployee(adminId, companyId, request)
        );
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDuplicateEmailWithConflict() {
        UUID adminId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        User activeAdmin = mock(User.class);
        when(activeAdmin.isActive()).thenReturn(true);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(activeAdmin));
        when(companyRepository.findByIdAndActiveTrue(companyId)).thenReturn(Optional.of(new Company("GeoSnap Demo S.L.")));
        when(membershipRepository.findActiveAdminRole(companyId, adminId)).thenReturn(Optional.of("COMPANY_ADMIN"));
        when(userRepository.findByEmailIgnoreCase("dev@geosnap.local")).thenReturn(Optional.of(mock(User.class)));

        CreateEmployeeRequest request = new CreateEmployeeRequest(
                "dev@geosnap.local", "ClaveSegura123!", "Duplicado", "User", CompanyRole.EMPLOYEE
        );

        ResponseStatusException conflict = assertThrows(
                ResponseStatusException.class,
                () -> service.createEmployee(adminId, companyId, request)
        );
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        verify(userRepository, never()).saveAndFlush(any());
    }
}
