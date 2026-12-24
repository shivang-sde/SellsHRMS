package com.sellspark.SellsHRMS.controller.api;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceAuditResponse;
import com.sellspark.SellsHRMS.service.attendance.AttendanceAuditService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("api/attendance/audit")
@RequiredArgsConstructor
public class AttendanceAuditReadController {

    private final AttendanceAuditService attendanceAuditService;

    @GetMapping("/summary/{summaryId}")
    public ResponseEntity<List<AttendanceAuditResponse>> getAuditHistoryBySummaryId(
            @PathVariable Long summaryId,
            @AuthenticationPrincipal UserPrincipal principal) {

        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        Long employeeId = principal.getEmployeeId();
        Long organisationId = principal.getOrganisationId();

        List<AttendanceAuditResponse> audit = attendanceAuditService.getAuditBySummaryId(
                summaryId, employeeId, organisationId, principal.getSystemRole());

        return ResponseEntity.ok(audit);
    }
}
