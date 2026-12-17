package com.sellspark.SellsHRMS.controller.api.connect;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.HrmsDirectoryReadCredential;
import com.sellspark.SellsHRMS.service.HrmsDirectoryReadCredentialService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/org-admin/hrms-directory-read-credentials")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
public class HrmsDirectoryReadCredentialAdminController {

    private final HrmsDirectoryReadCredentialService credentialService;

    @GetMapping
    public ResponseEntity<?> status(@AuthenticationPrincipal UserPrincipal principal) {
        Long organisationId = principal == null ? null : principal.getOrganisationId();
        if (organisationId == null) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "organisation_required"));
        }
        List<HrmsDirectoryReadCredential> credentials = credentialService.list(organisationId);
        long active = credentials.stream().filter(c -> Boolean.TRUE.equals(c.getIsActive())).count();
        String prefix = credentials.stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()))
                .findFirst()
                .map(HrmsDirectoryReadCredential::getKeyPrefix)
                .orElse(null);
        List<java.util.Map<String, Object>> summaries = credentials.stream()
                .map(c -> {
                    java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("id", c.getId());
                    row.put("keyPrefix", c.getKeyPrefix());
                    row.put("scope", c.getScope());
                    row.put("label", c.getLabel());
                    row.put("active", Boolean.TRUE.equals(c.getIsActive()));
                    row.put("createdAt", c.getCreatedAt());
                    row.put("revokedAt", c.getRevokedAt());
                    return row;
                })
                .toList();
        return ResponseEntity.ok(java.util.Map.of(
                "configured", active > 0,
                "activeCount", active,
                "keyPrefix", prefix == null ? "" : prefix,
                "credentials", summaries));
    }

    @PostMapping("/rotate")
    public ResponseEntity<?> rotate(@AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "label", required = false) String label) {
        Long organisationId = principal == null ? null : principal.getOrganisationId();
        if (organisationId == null) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "organisation_required"));
        }
        HrmsDirectoryReadCredentialService.GeneratedCredential generated =
                credentialService.rotate(organisationId, HrmsDirectoryReadCredential.SCOPE_DIRECTORY_READ,
                        principal.getId(), label);
        return ResponseEntity.ok(java.util.Map.of(
                "id", generated.id(),
                "rawKey", generated.rawKey(),
                "keyPrefix", generated.keyPrefix(),
                "scope", generated.scope(),
                "message", "Store this credential securely. It will not be shown again. Use header X-HRMS-Directory-Key."));
    }

    @PostMapping("/{id}/revoke")
    public ResponseEntity<?> revoke(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestParam(name = "reason", required = false) String reason) {
        Long organisationId = principal == null ? null : principal.getOrganisationId();
        credentialService.revoke(id, organisationId, reason);
        return ResponseEntity.ok(java.util.Map.of("revoked", true));
    }
}