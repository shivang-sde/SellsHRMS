package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.PasswordValidationException;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.RoleRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.security.CurrentUserAccess;
import com.sellspark.SellsHRMS.service.UserService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepo;
    private final OrganisationRepository orgRepo;
    private final PasswordEncoder passwordEncoder;

    @Override
    public User findByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.findByEmail(email).isPresent();
    }

    @Override
    public void deactivateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(
                        () -> new UsernameNotFoundException("Failed to deactivate, user not found with ID: " + userId));
        log.info("Deactivating user with ID: {}, current active status: {}", userId, user.getIsActive());
        user.setIsActive(false);
        userRepository.save(user);
    }

    @Override
    public void activateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(
                        () -> new UsernameNotFoundException("Failed to activate, user not found with ID: " + userId));
        log.info("Activating user with ID: {}, current active status: {}", userId, user.getIsActive());
        user.setIsActive(true);
        userRepository.save(user);
    }

    @Override
    public boolean matchesPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPasswordHash());
    }

    @Override
    public User createUser(String email, String rawPassword, String systemRole, String roleName, Long organisationId) {

        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered: " + email);
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setIsActive(true);
        user.setSystemRole(User.SystemRole.valueOf(systemRole));

        if (systemRole.equals("ORG_ADMIN")) {
            user.setOrgRole(
                    roleRepo.findByOrganisationIdAndNameIgnoreCase(1L, roleName)
                            .orElseThrow(() -> new RuntimeException("Role(ORG ADMIN) not found: " + roleName)));
        } else {
            user.setOrgRole(
                    roleRepo.findByOrganisationIdAndNameIgnoreCase(organisationId, roleName)
                            .orElseThrow(() -> new RuntimeException("Role not found: " + roleName)));
        }

        // Assign Organisation
        user.setOrganisation(
                orgRepo.findById(organisationId)
                        .orElseThrow(() -> new RuntimeException("Organisation not found: " + organisationId)));

        return userRepository.save(user);
    }

    @Override
    public User createAccountantUser(String email, String rawPassword, Long organisationId) {
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered: " + email);
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setIsActive(true);
        user.setSystemRole(User.SystemRole.ACCOUNTANT);

        // only set system role for accountant not need to have org role
        // // Assign organisation role (e.g. Accountant)
        // user.setOrgRole(
        // roleRepo.findByOrganisationIdAndNameIgnoreCase(organisationId, roleName)
        // .orElseThrow(() -> new RuntimeException("Role not found: " + roleName))
        // );

        // Assign Organisation
        user.setOrganisation(
                orgRepo.findById(organisationId)
                        .orElseThrow(() -> new RuntimeException("Organisation not found: " + organisationId)));

        return userRepository.save(user);
    }

    @Override
    public User createEmpUser(Long employeeId, String email, String rawPassword, String roleName, Long organisationId) {
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered: " + email);
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setIsActive(true);
        user.setSystemRole(User.SystemRole.EMPLOYEE);

        user.setOrgRole(
                roleRepo.findByOrganisationIdAndNameIgnoreCase(organisationId, roleName)
                        .orElseThrow(() -> new RuntimeException("Role not found: " + roleName)));
        // Assign Organisation
        user.setOrganisation(
                orgRepo.findById(organisationId)
                        .orElseThrow(() -> new RuntimeException("Organisation not found: " + organisationId)));

        // Set Employee link
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found: " + employeeId));
        user.setEmployee(emp);

        return userRepository.save(user);
    }

    @Override
    public User getCurrentUser() {
        // This is a placeholder implementation.
        // In a real application, you would retrieve the currently authenticated user
        // from the security context.
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void changePassword(String email, String currentPassword, String newPassword) {
        log.info("🔐 [CHANGE_PASSWORD_ATTEMPT] email={}", email);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new PasswordValidationException("Current password is incorrect");
        }

        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new PasswordValidationException("New password cannot be the same as current password");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setChangePasswordDate(LocalDateTime.now());
        userRepository.save(user);
    }

        @Override
    public void adminResetPassword(Long userId, String newPassword) {
        // Phase 5.7-B3 authorization. Policy from the existing role model:
        // - SUPER_ADMIN may reset any user's password (cross-organisation).
        // - ORG_ADMIN, or a user with the USER_ADMIN permission (the employee
        //   list UI already shows Reset to them), may reset only users in
        //   their own organisation.
        // - Everyone else is refused before any password is touched.
        // Ownership comes from the logged-in principal, never from the request.
        UserPrincipal principal = CurrentUserAccess.currentPrincipalOrNull();
        boolean superAdmin = CurrentUserAccess.isSuperAdmin(principal);
        boolean orgAdmin = CurrentUserAccess.isOrgAdmin(principal);
        boolean userAdminPermission = CurrentUserAccess.hasPermissionUserAdmin(principal);

        if (principal == null || (!superAdmin && !orgAdmin && !userAdminPermission)) {
            log.warn("[ADMIN_RESET_PASSWORD] denied: caller is not allowed to reset passwords");
            throw new AccessDeniedException("Access denied");
        }

        if (userId == null) {
            log.warn("[ADMIN_RESET_PASSWORD] denied: target user id is missing");
            throw new AccessDeniedException("Access denied");
        }

        // One message for "no such user" and "not your organisation", so an
        // unrelated account cannot be probed by id.
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied"));

        Long targetOrganisationId = user.getOrganisation() != null ? user.getOrganisation().getId() : null;
        if (!superAdmin && !CurrentUserAccess.canAccessOrganisation(principal, targetOrganisationId)) {
            log.warn("[ADMIN_RESET_PASSWORD] denied: target is outside the caller organisation");
            throw new AccessDeniedException("Access denied");
        }

        log.info("[ADMIN_RESET_PASSWORD] callerId={} callerRole={} targetUserId={}",
                principal.getId(), principal.getSystemRole(), userId);

        // No need to validate current password (admin override)
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setChangePasswordDate(LocalDateTime.now());
        userRepository.save(user);

        log.info("Admin successfully reset password for userId={}", userId);
    }

}
