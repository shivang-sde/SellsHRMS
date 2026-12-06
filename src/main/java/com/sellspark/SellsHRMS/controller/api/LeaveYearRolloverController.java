package com.sellspark.SellsHRMS.controller.api;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverRequest;
import com.sellspark.SellsHRMS.service.LeaveYearRolloverService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * Organisation-admin leave year rollover: selectable years, read-only preview
 * and idempotent preparation of the missing balance rows.
 */
@RestController
@RequestMapping("/api/admin/leave/rollover")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
public class LeaveYearRolloverController {

    private final LeaveYearRolloverService rolloverService;

    @GetMapping("/years")
    public ResponseEntity<?> years(HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", rolloverService.availableYears(orgId(session))));
    }

    @GetMapping("/preview")
    public ResponseEntity<?> preview(@RequestParam String leaveYear, HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", rolloverService.preview(orgId(session), leaveYear)));
    }

    @PostMapping("/prepare")
    public ResponseEntity<?> prepare(@RequestBody LeaveYearRolloverRequest request, HttpSession session,
            Authentication authentication) {
        var result = rolloverService.prepare(orgId(session),
                request != null ? request.getLeaveYear() : null, actor(authentication));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.getMessage(),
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
