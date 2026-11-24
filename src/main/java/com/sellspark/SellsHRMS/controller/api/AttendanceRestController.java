package com.sellspark.SellsHRMS.controller.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceSummaryResponse;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse;
import com.sellspark.SellsHRMS.dto.attendance.PunchInRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchOutRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchPreCheckResponse;
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
import com.sellspark.SellsHRMS.entity.PunchInOut;
import com.sellspark.SellsHRMS.service.AttendanceService;
import com.sellspark.SellsHRMS.service.EmployeeService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("api/attendance")
@RequiredArgsConstructor
public class AttendanceRestController {

    private final AttendanceService attendanceService;
    private final EmployeeService employeeService;

    // Employee punches in. Identity and time are server-authoritative.
    @PostMapping("/punch-in")
    public ResponseEntity<AttendanceTodayResponse> punchIn(@RequestBody PunchInRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long employeeId = requireEmployeeId(principal);
        request.setSource(PunchInOut.Source.WEB.name());
        attendanceService.punchIn(employeeId, request);
        return ResponseEntity.ok(attendanceService.getTodayState(employeeId));
    }

    // Employee punches out. The open punch is resolved from the session employee.
    @PostMapping("/punch-out")
    public ResponseEntity<AttendanceTodayResponse> punchOut(@RequestBody PunchOutRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long employeeId = requireEmployeeId(principal);
        attendanceService.punchOut(employeeId, request);
        return ResponseEntity.ok(attendanceService.getTodayState(employeeId));
    }

    // Canonical state used by the dashboard attendance hero.
    @GetMapping("/my/state")
    public ResponseEntity<AttendanceTodayResponse> getMyAttendanceState(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(attendanceService.getTodayState(requireEmployeeId(principal)));
    }

    // Get today's punch record for the signed-in employee
    @GetMapping("/my/today")
    public ResponseEntity<PunchRecordResponse> getMyTodayPunch(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(attendanceService.getTodayPunch(requireEmployeeId(principal)));
    }

    // Get the signed-in employee's attendance history.
    @GetMapping("/my/history")
    public ResponseEntity<List<PunchRecordResponse>> getMyAttendanceHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(attendanceService.getEmployeeAttendance(
                requireEmployeeId(principal), startDate, endDate));
    }

    // Get today's punch record for an employee. Self-service only.
    @GetMapping("/today/{employeeId}")
    public ResponseEntity<PunchRecordResponse> getTodayPunch(@PathVariable Long employeeId,
            @AuthenticationPrincipal UserPrincipal principal) {
        requireSelf(employeeId, principal);
        return ResponseEntity.ok(attendanceService.getTodayPunch(employeeId));
    }

    // Get punch records by employee and date range. Self, same-org admin, or super admin.
    @GetMapping("/employee/{employeeId}")
    @PreAuthorize("hasAnyAuthority('EMPLOYEE','ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<List<PunchRecordResponse>> getEmployeeAttendance(@PathVariable Long employeeId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        requireEmployeeHistoryAccess(employeeId, principal);
        return ResponseEntity.ok(attendanceService.getEmployeeAttendance(employeeId, startDate, endDate));
    }

    // Get attendance summary for an employee. Self-service only.
    @GetMapping("/summary/{employeeId}")
    public ResponseEntity<AttendanceSummaryResponse> getAttedanceSummary(@PathVariable Long employeeId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        requireSelf(employeeId, principal);
        return ResponseEntity.ok(attendanceService.getAttendanceSummary(employeeId, startDate, endDate));
    }

    // Admin: Get all attendance for today
    @GetMapping("/today/org/{orgId}")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<List<PunchRecordResponse>> getTodayOrgAttendance(@PathVariable Long orgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        requireOrgAccess(orgId, principal);
        return ResponseEntity.ok(attendanceService.getTodayOrgAttendance(orgId));
    }

    @GetMapping("/org/{orgId}")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<List<PunchRecordResponse>> getOrgAttendanceByDate(@PathVariable Long orgId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        requireOrgAccess(orgId, principal);
        return ResponseEntity.ok(attendanceService.getOrgAttendanceByRange(orgId, startDate, endDate));
    }

    @PutMapping("/update")
    public ResponseEntity<PunchRecordResponse> updateAttendance(@RequestBody PunchRecordResponse request) {
        return ResponseEntity.ok(attendanceService.updateAttendance(request));
    }

    /**
     * Compatibility pre-check endpoint. It is now a projection of the canonical
     * server state; the front-end should use /my/state instead.
     */
    @GetMapping("/pre-check")
    public ResponseEntity<PunchPreCheckResponse> punchPreCheck(
            @RequestParam Long employeeId,
            @RequestParam Long orgId,
            @AuthenticationPrincipal UserPrincipal principal) {

        requireSelf(employeeId, orgId, principal);
        return ResponseEntity.ok(toPreCheck(attendanceService.getTodayState(employeeId)));
    }

    // Pre-check for the signed-in employee. Identity comes from the session.
    @GetMapping("/my/pre-check")
    public ResponseEntity<PunchPreCheckResponse> getMyPreCheck(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(toPreCheck(attendanceService.getTodayState(requireEmployeeId(principal))));
    }

    private PunchPreCheckResponse toPreCheck(AttendanceTodayResponse state) {
        return PunchPreCheckResponse.builder()
                .state(state.getState())
                .reasonCode(state.getReasonCode())
                .reason(state.getReason())
                .canPunchOut(state.isCanPunchOut())
                .holiday(state.isHoliday())
                .holidayName(state.getHolidayName())
                .holidayType(state.getHolidayType())
                .onLeave(state.isOnLeave())
                .weekOff(state.isWeekOff())
                .weekOffDay(state.getWeekOffDay())
                .officeStart(state.getOfficeStart())
                .officeClosed(state.getOfficeClosed())
                .lateGraceMinutes(state.getLateGraceMinutes())
                .withinShiftWindow(state.isWithinShiftWindow())
                .shiftStatus(state.getShiftStatus())
                .canPunchIn(state.isCanPunchIn())
                .build();
    }

    private Long requireEmployeeId(UserPrincipal principal) {
        if (principal == null || principal.getEmployeeId() == null) {
            throw new AccessDeniedException("An employee profile is required");
        }
        return principal.getEmployeeId();
    }

    private void requireSelf(Long employeeId, UserPrincipal principal) {
        if (principal == null || principal.getEmployeeId() == null
                || !Objects.equals(employeeId, principal.getEmployeeId())) {
            throw new AccessDeniedException("You can only view your own attendance");
        }
    }

    private void requireSelf(Long employeeId, Long orgId, UserPrincipal principal) {
        requireSelf(employeeId, principal);
        if (!Objects.equals(orgId, principal.getOrganisationId())) {
            throw new AccessDeniedException("You can only view your own attendance");
        }
    }

    private void requireOrgAccess(Long orgId, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean superAdmin = "SUPER_ADMIN".equals(principal.getSystemRole());
        if (!superAdmin && !Objects.equals(orgId, principal.getOrganisationId())) {
            throw new AccessDeniedException("Organisation attendance access denied");
        }
    }

    private void requireEmployeeHistoryAccess(Long employeeId, UserPrincipal principal) {
        if (principal == null || principal.getEmployeeId() == null) {
            throw new AccessDeniedException("An employee profile is required");
        }
        if (Objects.equals(employeeId, principal.getEmployeeId())) {
            return;
        }
        if ("SUPER_ADMIN".equals(principal.getSystemRole())) {
            return;
        }
        boolean orgAdmin = "ORG_ADMIN".equals(principal.getSystemRole());
        if (!orgAdmin) {
            throw new AccessDeniedException("You can only view your own attendance");
        }
        if (employeeService.getByIdAndOrg(employeeId, principal.getOrganisationId()) == null) {
            throw new AccessDeniedException("You can only view attendance in your organisation");
        }
    }
}
