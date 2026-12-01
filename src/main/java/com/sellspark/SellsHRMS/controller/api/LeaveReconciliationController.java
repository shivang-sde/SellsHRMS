package com.sellspark.SellsHRMS.controller.api;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.ReconciliationReport;
import com.sellspark.SellsHRMS.entity.LeaveReconciliationAudit;
import com.sellspark.SellsHRMS.service.LeaveReconciliationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/leave/reconciliation")
@RequiredArgsConstructor
public class LeaveReconciliationController {

    private final LeaveReconciliationService reconciliationService;

    /**
     * With leaveYear: one report. Without: every active year for the org.
     * Returns HTTP 500 when any report is unhealthy so monitoring can alert.
     */
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
    @GetMapping
    public ResponseEntity<?> reconcile(@RequestParam Long orgId,
            @RequestParam(required = false) String leaveYear) {
        if (leaveYear == null || leaveYear.isBlank()) {
            List<ReconciliationReport> reports = reconciliationService.reconcileAll(orgId);
            boolean healthy = reports.stream().allMatch(ReconciliationReport::isHealthy);
            return ResponseEntity.status(healthy ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("healthy", healthy, "reports", reports));
        }
        ReconciliationReport report = reconciliationService.reconcile(orgId, leaveYear);
        return ResponseEntity.status(report.isHealthy() ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR)
                .body(report);
    }

    /** Explicit, audited repair. Never called by the scheduler. */
    @PreAuthorize("hasAuthority('SUPER_ADMIN')")
    @PostMapping("/heal")
    public ResponseEntity<?> heal(@RequestParam Long orgId,
            @RequestParam String leaveYear,
            Authentication authentication) {
        Long actorUserId = authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal
                ? principal.getId()
                : null;
        List<LeaveReconciliationAudit> repairs = reconciliationService.heal(orgId, leaveYear, actorUserId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "repairCount", repairs.size(),
                "repairs", repairs));
    }
}
