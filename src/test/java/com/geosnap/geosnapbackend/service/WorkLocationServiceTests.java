package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
 * Tests unitarios para WorkLocationService (GET /api/v1/work-locations).
 */
class WorkLocationServiceTests {

    @Test
    void returnsAssignedWorkLocationsForActiveUser() {
        UserRepository userRepository = mock(UserRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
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

        WorkLocationService service = new WorkLocationService(userRepository, membershipRepository);
        List<WorkLocationSummary> result = service.getActiveWorkLocations(userId);

        assertEquals(1, result.size());
        assertEquals("Oficina Central Demo", result.getFirst().name());
        assertEquals(100, result.getFirst().radiusMeters());
    }

    @Test
    void rejectsInactiveUserWithUnauthorized() {
        UserRepository userRepository = mock(UserRepository.class);
        CompanyMembershipRepository membershipRepository = mock(CompanyMembershipRepository.class);
        UUID userId = UUID.randomUUID();

        User inactiveUser = mock(User.class);
        when(inactiveUser.isActive()).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(inactiveUser));

        WorkLocationService service = new WorkLocationService(userRepository, membershipRepository);
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getActiveWorkLocations(userId)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(membershipRepository, never()).findActiveWorkLocationsForUser(userId);
    }
}
