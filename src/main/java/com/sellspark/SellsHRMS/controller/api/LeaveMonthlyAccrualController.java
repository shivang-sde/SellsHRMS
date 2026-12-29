package com.sellspark.SellsHRMS.controller.api;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunRequest;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.service.LeaveMonthlyAccrualService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * Organisation-admin monthly accrual preview and manual execution. The
 * organisation always comes from the authenticated session; there is no
 * cross-organisation or bypass route.
 */
@RestController
@RequestMapping("/api/admin/leave/accruals")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ORG_ADMIN', 'SUPER_ADMIN')")
public class LeaveMonthlyAccrualController {

    private final LeaveMonthlyAccrualService accrualService;

    @GetMapping("/preview")
    public ResponseEntity<?> preview(@RequestParam(required = false) String period, HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", accrualService.preview(orgId(session), period)));
    }

    @PostMapping("/run")
    public ResponseEntity<?> run(@RequestBody(required = false) LeaveAccrualRunRequest request,
            HttpSession session, Authentication authentication) {
        LeaveAccrualRunResultDTO result = accrualService.executeManual(
                orgId(session), request != null ? request.getPeriod() : null, actor(authentication));
        HttpStatus status = switch (result.getOutcome()) {
            case COMPLETED, ALREADY_COMPLETED -> HttpStatus.OK;
            case PROCESSING, FAILED -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status).body(Map.of(
                "success", status.is2xxSuccessful(),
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
