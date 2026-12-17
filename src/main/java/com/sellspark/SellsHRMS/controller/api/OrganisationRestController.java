package com.sellspark.SellsHRMS.controller.api;

import com.sellspark.SellsHRMS.dto.admin.OrgAdminSummaryDTO;
import com.sellspark.SellsHRMS.dto.organisation.*;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.service.OrganisationAdminService;
import com.sellspark.SellsHRMS.service.OrganisationPolicyService;
import com.sellspark.SellsHRMS.service.OrganisationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organisation")
@RequiredArgsConstructor
public class OrganisationRestController {

    private final OrganisationService organisationService;
    private final OrganisationPolicyService organisationPolicyService;
    private final OrganisationAdminService orgAdminService;

    // Create organisation (option A: may include admin inside create DTO)
    // Phase 5.7-B3: super admin only. The service checks again, so this is
    // not the only line of defence.
    @PreAuthorize("hasAuthority('SUPER_ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<OrganisationDTO> create(@RequestBody OrganisationDTO dto) {
        OrganisationDTO saved = organisationService.createBySuperAdmin(dto);
        return ResponseEntity.ok(saved);
    }

    // Get one
    @GetMapping("/{id}")
    public ResponseEntity<OrganisationDTO> get(@PathVariable Long id) {
        OrganisationDTO dto = organisationService.getById(id);
        return ResponseEntity.ok(dto);
    }

    // Delete
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        organisationService.delete(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/prefix/{empPrefix}")
    public ResponseEntity<Boolean> checkEmpPrefix(@PathVariable String empPrefix) {
        boolean exists = organisationService.existsByEmpPrefix(empPrefix);
        return ResponseEntity.ok(exists);
    }

    @PostMapping("/{orgId}/policy/create")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<OrganisationPolicyDTO> createOrganisationPolicy(@PathVariable Long orgId,
            @RequestBody OrganisationPolicyDTO dto,
            @AuthenticationPrincipal UserPrincipal principal) {
        requirePolicyOrgAccess(principal, orgId);
        validateOtpEnableTransition(principal, dto);
        organisationPolicyService.createOrUpdatePolicy(orgId, dto);
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/{orgId}/policy")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<OrganisationPolicyDTO> getOrganisationPolicy(@PathVariable Long orgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        requirePolicyOrgAccess(principal, orgId);
        OrganisationPolicyDTO policy = organisationPolicyService.getOrganisationPolicyByOrgId(orgId);
        return ResponseEntity.ok(policy);
    }

    @PutMapping("/{orgId}/policy/{policyId}/update")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<OrganisationPolicyDTO> updateOrganisationPolicy(@PathVariable Long orgId,
            @PathVariable Long policyId, @RequestBody OrganisationPolicyDTO dto,
            @AuthenticationPrincipal UserPrincipal principal) {
        requirePolicyOrgAccess(principal, orgId);
        validateOtpEnableTransition(principal, dto);
        organisationPolicyService.createOrUpdatePolicy(orgId, dto);
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/policy/otp-login")
    @PreAuthorize("hasAuthority('ORG_ADMIN')")
    public ResponseEntity<OrganisationPolicyDTO> getOtpLoginPolicy(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(organisationPolicyService.getOtpLoginPolicy(principal));
    }

    @PutMapping("/policy/otp-login")
    @PreAuthorize("hasAuthority('ORG_ADMIN')")
    public ResponseEntity<OrganisationPolicyDTO> updateOtpLoginPolicy(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody OrganisationPolicyDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("OTP login policy is required");
        }
        OrganisationPolicyDTO updated =
                organisationPolicyService.updateOtpLoginEnabled(principal, dto.getOtpLoginEnabled());
        return ResponseEntity.ok(updated);
    }

    private void validateOtpEnableTransition(UserPrincipal principal, OrganisationPolicyDTO dto) {
        if (dto == null || !"ORG_ADMIN".equals(principal.getSystemRole())
                || !Boolean.TRUE.equals(dto.getOtpLoginEnabled())) {
            return;
        }
        boolean alreadyEnabled = organisationPolicyService.getPolicyForOrg(principal.getOrganisationId())
                .map(OrganisationPolicy::getOtpLoginEnabled)
                .map(Boolean.TRUE::equals)
                .orElse(false);
        if (!alreadyEnabled) {
            organisationPolicyService.validateOtpLoginSmtpConfiguration(principal);
        }
    }

    private void requirePolicyOrgAccess(UserPrincipal principal, Long orgId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if ("SUPER_ADMIN".equals(principal.getSystemRole())) {
            return;
        }
        if (!"ORG_ADMIN".equals(principal.getSystemRole())
                || principal.getOrganisationId() == null
                || !principal.getOrganisationId().equals(orgId)) {
            throw new AccessDeniedException("Organisation policy access denied");
        }
    }

    // List all (summary)
    @GetMapping
    public ResponseEntity<List<OrganisationDTO>> list() {
        List<OrganisationDTO> list = organisationService.getAllOrganisations();
        return ResponseEntity.ok(list);
    }

    // List admins of organisation
    @GetMapping("/{id}/admins")
    public ResponseEntity<List<OrgAdminSummaryDTO>> getAdmins(@PathVariable Long id) {
        List<OrgAdminSummaryDTO> admins = orgAdminService.getByOrganisationId(id);
        return ResponseEntity.ok(admins);
    }

}
