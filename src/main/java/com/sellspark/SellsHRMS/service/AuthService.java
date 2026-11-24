package com.sellspark.SellsHRMS.service;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final AccessService accessService;
    private final PasswordEncoder passwordEncoder;

    public UserPrincipal authenticate(String email, String rawPassword,
            HttpServletRequest request) {

        UserPrincipal principal = verifyPassword(email, rawPassword);
        if (principal == null) {
            return null;
        }
        return authenticateVerifiedUser(principal.getId(), request);
    }

    public UserPrincipal verifyPassword(String email, String rawPassword) {
        User user = userRepository.findByEmailWithDetails(email).orElse(null);
        if (user == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())
                || !Boolean.TRUE.equals(user.getIsActive())) {
            return null;
        }
        return buildPrincipal(user);
    }

    public UserPrincipal authenticateVerifiedUser(Long userId, HttpServletRequest request) {
        User user = userRepository.findByIdWithDetails(userId).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            return null;
        }

        HttpSession existingSession = request.getSession(false);
        if (existingSession != null) {
            request.changeSessionId();
        }

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);
        UserPrincipal principal = buildPrincipal(user);
        Organisation org = user.getOrganisation();

        List<String> modules = accessService.getModuleCodesForUser(user.getId());
        Set<String> perms = principal.getPermissions();
        String userName = principal.getName();

        // determine authorities
        List<GrantedAuthority> authorities = new ArrayList<>();

        // Add system-level enum role (SUPER_ADMIN / ORG_ADMIN / EMPLOYEE)
        if (user.getSystemRole() != null)
            authorities.add(new SimpleGrantedAuthority(user.getSystemRole().name()));

        // Add org-level role (e.g., HR, MANAGER)
        if (user.getOrgRole() != null)
            authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getOrgRole().getName().toUpperCase()));

        // set Spring Security context (so .authenticated() checks pass), Add all
        // permission codes (LEAVE_VIEW_SELF, etc.)
        authorities.addAll(perms.stream()
                .map(SimpleGrantedAuthority::new)
                .toList());

        // Bind to SecurityContext
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(principal, null,
                authorities);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        // store context into HTTP session (for subsequent requests)
        HttpSession session = request.getSession(true);

        /*
         * Remove manual saving of SPRING_SECURITY_CONTEXT in your AuthService
         * Spring Security automatically stores the SecurityContext into session at the
         * end of the request. manual setAttribute is redundant and causing duplicates.
         */
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);


        // also store convenience items for JSPs (modules + role)
        session.setAttribute("USER_ID", user.getId());
        session.setAttribute("LAST_LOGIN", user.getLastLogin());
        session.setAttribute("EMAIL", user.getEmail());
        session.setAttribute("USER_NAME", userName);
        session.setAttribute("USER_PHOTO_URL", user.getEmployee() != null ? user.getEmployee().getPhotoUrl() : null);
        session.setAttribute("EMP_ID", user.getEmployee() != null ? user.getEmployee().getId() : null);
        session.setAttribute("SYSTEM_ROLE", principal.getSystemRole());
        session.setAttribute("ORG_ROLE", principal.getOrgRole());
        session.setAttribute("ORG_ID", principal.getOrganisationId());
        session.setAttribute("LOGO_URL", org.getLogoUrl());
        session.setAttribute("PERMISSIONS", perms);
        session.setAttribute("MODULES", modules);

        log.info("Authenticated [{}] | Org={} | Modules={} | Role={}",
                user.getEmail(), org != null ? org.getName() : "none", modules.size(), principal.getOrgRole());

        return principal;
    }

    private UserPrincipal buildPrincipal(User user) {
        String userName = resolveUserDisplayName(user);
        Set<String> permissions = accessService.getPermissionsForUser(user.getId());
        return UserPrincipal.builder()
                .id(user.getId())
                .email(user.getEmail())
                .name(userName)
                .systemRole(user.getSystemRole() != null ? user.getSystemRole().toString() : "USER")
                .orgRole(user.getOrgRole() != null ? user.getOrgRole().getName() : "NONE")
                .organisationId(user.getOrganisation() != null ? user.getOrganisation().getId() : null)
                .employeeId(user.getEmployee() != null ? user.getEmployee().getId() : null)
                .permissions(permissions)
                .lastLogin(user.getLastLogin())
                .active(Boolean.TRUE.equals(user.getIsActive()))
                .build();
    }

    private String resolveUserDisplayName(User user) {
        if (user.getSystemRole() == User.SystemRole.SUPER_ADMIN)
            return "Super Admin";
        if (user.getSystemRole() == User.SystemRole.ORG_ADMIN && user.getOrganisation() != null
                && user.getOrganisation().getOrgAdmin() != null)
            return user.getOrganisation().getOrgAdmin().getFullName();
        if (user.getSystemRole() == User.SystemRole.EMPLOYEE && user.getEmployee() != null)
            return user.getEmployee().getFirstName() + " " + user.getEmployee().getLastName();
        return "User";
    }

}
