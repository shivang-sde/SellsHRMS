package com.sellspark.SellsHRMS.controller.api;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentRequest;
import com.sellspark.SellsHRMS.service.LeaveBalanceAdjustmentService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * Organisation-admin leave balance management: balance details, adjustment
 * preview, apply and the immutable adjustment history.
 */
@RestController
@RequestMapping("/api/admin/leave/balances")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
public class LeaveBalanceAdjustmentController {

    private final LeaveBalanceAdjustmentService adjustmentService;

    @GetMapping("/{balanceId}")
    public ResponseEntity<?> getBalance(@PathVariable Long balanceId, HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", adjustmentService.getBalance(orgId(session), balanceId)));
    }

    @GetMapping("/{balanceId}/adjustments")
    public ResponseEntity<?> getBalanceHistory(@PathVariable Long balanceId, HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", adjustmentService.historyForBalance(orgId(session), balanceId)));
    }

    @GetMapping("/adjustments")
    public ResponseEntity<?> getHistory(@RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long leaveTypeId,
            @RequestParam(required = false) String leaveYear,
            HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", adjustmentService.history(orgId(session), employeeId, leaveTypeId, leaveYear)));
    }

    @PostMapping("/{balanceId}/adjustments/preview")
    public ResponseEntity<?> preview(@PathVariable Long balanceId,
            @RequestBody LeaveBalanceAdjustmentRequest request,
            HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", adjustmentService.preview(orgId(session), balanceId, request)));
    }

    @PostMapping("/{balanceId}/adjustments")
    public ResponseEntity<?> apply(@PathVariable Long balanceId,
            @RequestBody LeaveBalanceAdjustmentRequest request,
            HttpSession session,
            Authentication authentication) {
        var result = adjustmentService.apply(orgId(session), balanceId, request, actor(authentication));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Leave balance adjusted successfully",
                "data", result));
    }

    private Long orgId(HttpSession session) {
        Object value = session.getAttribute("ORG_ID");
        if (value instanceof Long id) {
            return id;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    private AdjustmentActor actor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return new AdjustmentActor(principal.getId(), principal.getEmployeeId(), principal.getName(),
                    principal.getSystemRole());
        }
        return null;
    }
}
