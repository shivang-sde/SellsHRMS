package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;

@ExtendWith(MockitoExtension.class)
class GreetingOrganisationContextServiceTest {

    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private GreetingOrganisationContextService service;

    @Test
    void derivesTenantAndRoleFromTheDatabaseIdentity() {
        Organisation organisation = Organisation.builder().id(10L).isActive(true).build();
        User user = User.builder()
                .id(20L)
                .organisation(organisation)
                .systemRole(User.SystemRole.ORG_ADMIN)
                .isActive(true)
                .build();
        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .organisationId(organisation.getId())
                .systemRole("ORG_ADMIN")
                .build();
        when(userRepository.findByIdWithDetails(user.getId())).thenReturn(Optional.of(user));

        assertEquals(organisation.getId(), service.requireAdministrator(principal).organisation().getId());
    }

    @Test
    void rejectsPrincipalWhoseOrganisationDoesNotMatchTheDatabaseIdentity() {
        Organisation organisation = Organisation.builder().id(10L).isActive(true).build();
        User user = User.builder()
                .id(20L)
                .organisation(organisation)
                .systemRole(User.SystemRole.ORG_ADMIN)
                .isActive(true)
                .build();
        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .organisationId(99L)
                .systemRole("ORG_ADMIN")
                .build();
        when(userRepository.findByIdWithDetails(user.getId())).thenReturn(Optional.of(user));

        assertThrows(AccessDeniedException.class, () -> service.requireAdministrator(principal));
    }

    @Test
    void rejectsEmployeeEvenWhenThePrincipalClaimsToBeAnAdministrator() {
        Organisation organisation = Organisation.builder().id(10L).isActive(true).build();
        User user = User.builder()
                .id(20L)
                .organisation(organisation)
                .systemRole(User.SystemRole.EMPLOYEE)
                .isActive(true)
                .build();
        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .organisationId(organisation.getId())
                .systemRole("ORG_ADMIN")
                .build();
        when(userRepository.findByIdWithDetails(user.getId())).thenReturn(Optional.of(user));

        assertThrows(AccessDeniedException.class, () -> service.requireAdministrator(principal));
    }
}
