package com.sellspark.SellsHRMS.service.greetings;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingOrganisationContextService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public GreetingAdministratorContext requireAdministrator(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated organisation administrator required");
        }

        User user = userRepository.findByIdWithDetails(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Authenticated organisation administrator required"));

        if (!Boolean.TRUE.equals(user.getIsActive())
                || user.getSystemRole() != User.SystemRole.ORG_ADMIN
                || user.getOrganisation() == null
                || !Boolean.TRUE.equals(user.getOrganisation().getIsActive())
                || principal.getOrganisationId() == null
                || !principal.getOrganisationId().equals(user.getOrganisation().getId())) {
            throw new AccessDeniedException("Organisation greeting access denied");
        }

        return new GreetingAdministratorContext(user, user.getOrganisation());
    }
}
