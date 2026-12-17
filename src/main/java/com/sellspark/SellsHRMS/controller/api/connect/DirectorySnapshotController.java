package com.sellspark.SellsHRMS.controller.api.connect;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.DirectorySnapshotResponse;
import com.sellspark.SellsHRMS.service.DirectorySnapshotService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/hrms")
@RequiredArgsConstructor
public class DirectorySnapshotController {

    private final DirectorySnapshotService directorySnapshotService;

    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN','directory:read','HRMS_DIRECTORY_READ','SERVICE_DIRECTORY_READ')")
    @GetMapping("/directory-snapshot")
    public ResponseEntity<Object> snapshot(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "cursor", required = false) String cursor,
            @RequestParam(name = "batchSize", required = false) Integer batchSize) {

        if (principal == null || principal.getOrganisationId() == null) {
            return ResponseEntity.status(403).build();
        }

        try {
            DirectorySnapshotResponse body = directorySnapshotService.snapshot(
                    principal.getOrganisationId(), cursor, batchSize);
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException ex) {
            String code = ex.getMessage() != null && ex.getMessage().contains("cursor")
                    ? "invalid_pagination_cursor" : "invalid_request";
            // Use the two-field integration envelope for consistency.
            String msg = ex.getMessage() == null ? "Invalid request." : ex.getMessage();
            java.util.Map<String, Object> err = new java.util.LinkedHashMap<>();
            err.put("error", code);
            err.put("message", msg);
            return ResponseEntity.badRequest().body(err);
        }
    }
}
