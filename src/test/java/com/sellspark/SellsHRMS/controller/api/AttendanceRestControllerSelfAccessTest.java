package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse;
import com.sellspark.SellsHRMS.dto.attendance.PunchInRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchOutRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchPreCheckResponse;
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
import com.sellspark.SellsHRMS.entity.PunchInOut;
import com.sellspark.SellsHRMS.dto.employee.EmployeeDetailResponse;
import com.sellspark.SellsHRMS.service.AttendanceService;
import com.sellspark.SellsHRMS.service.EmployeeService;

@ExtendWith(MockitoExtension.class)
class AttendanceRestControllerSelfAccessTest {

    @Mock
    private AttendanceService attendanceService;
    @Mock
    private EmployeeService employeeService;

    @InjectMocks
    private AttendanceRestController controller;

    @Test
    void myTodayPunchUsesSessionEmployee() {
        UserPrincipal principal = principal(1L, 10L);
        PunchRecordResponse record = new PunchRecordResponse();
        when(attendanceService.getTodayPunch(10L)).thenReturn(record);

        ResponseEntity<PunchRecordResponse> response = controller.getMyTodayPunch(principal);

        assertSame(record, response.getBody());
        verify(attendanceService).getTodayPunch(10L);
    }

    @Test
    void myTodayPunchDeniesMissingEmployeeProfile() {
        UserPrincipal principal = principal(1L, null);

        assertThrows(AccessDeniedException.class, () -> controller.getMyTodayPunch(principal));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void todayPunchDeniesAnotherEmployee() {
        UserPrincipal principal = principal(1L, 10L);

        assertThrows(AccessDeniedException.class, () -> controller.getTodayPunch(20L, principal));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void todayPunchAllowsOwnEmployeeId() {
        UserPrincipal principal = principal(1L, 10L);
        PunchRecordResponse record = new PunchRecordResponse();
        when(attendanceService.getTodayPunch(10L)).thenReturn(record);

        ResponseEntity<PunchRecordResponse> response = controller.getTodayPunch(10L, principal);

        assertSame(record, response.getBody());
        verify(attendanceService).getTodayPunch(10L);
    }

    @Test
    void preCheckDeniesAnotherOrganisation() {
        UserPrincipal principal = principal(1L, 10L);

        assertThrows(AccessDeniedException.class,
                () -> controller.punchPreCheck(10L, 2L, principal));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void myPreCheckProjectsCanonicalState() {
        UserPrincipal principal = principal(1L, 10L);
        AttendanceTodayResponse state = AttendanceTodayResponse.builder()
                .state("NOT_STARTED")
                .reasonCode("OK")
                .reason("Ready to start your workday.")
                .canPunchIn(true)
                .officeStart("10:00")
                .officeClosed("19:00")
                .lateGraceMinutes(10)
                .withinShiftWindow(true)
                .shiftStatus("WITHIN_SHIFT")
                .build();
        when(attendanceService.getTodayState(10L)).thenReturn(state);

        ResponseEntity<PunchPreCheckResponse> response = controller.getMyPreCheck(principal);

        assertEquals("10:00", response.getBody().getOfficeStart());
        assertEquals("NOT_STARTED", response.getBody().getState());
        assertEquals("OK", response.getBody().getReasonCode());
        verify(attendanceService).getTodayState(10L);
    }

    @Test
    void myPreCheckDeniesAdminWithoutEmployeeProfile() {
        UserPrincipal principal = principal(1L, null);

        assertThrows(AccessDeniedException.class, () -> controller.getMyPreCheck(principal));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void punchInIgnoresBrowserIdentityAndForcesWebSource() {
        UserPrincipal principal = principal(1L, 10L);
        PunchInRequest request = new PunchInRequest();
        request.setSource(PunchInOut.Source.BIOMETRIC.name());
        AttendanceTodayResponse state = AttendanceTodayResponse.builder().state("PUNCHED_IN").build();
        when(attendanceService.getTodayState(10L)).thenReturn(state);

        ResponseEntity<AttendanceTodayResponse> response = controller.punchIn(request, principal);

        assertSame(state, response.getBody());
        assertEquals("WEB", request.getSource());
        verify(attendanceService).punchIn(10L, request);
    }

    @Test
    void punchOutUsesSessionEmployeeWithoutPunchId() {
        UserPrincipal principal = principal(1L, 10L);
        PunchOutRequest request = new PunchOutRequest();
        AttendanceTodayResponse state = AttendanceTodayResponse.builder().state("PUNCHED_OUT").build();
        when(attendanceService.getTodayState(10L)).thenReturn(state);

        ResponseEntity<AttendanceTodayResponse> response = controller.punchOut(request, principal);

        assertSame(state, response.getBody());
        verify(attendanceService).punchOut(10L, request);
    }

    @Test
    void myHistoryUsesSessionEmployee() {
        UserPrincipal principal = principal(1L, 10L);
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);
        when(attendanceService.getEmployeeAttendance(10L, start, end)).thenReturn(List.of());

        controller.getMyAttendanceHistory(principal, start, end);

        verify(attendanceService).getEmployeeAttendance(10L, start, end);
    }

    @Test
    void summaryDeniesAnotherEmployee() {
        UserPrincipal principal = principal(1L, 10L);

        assertThrows(AccessDeniedException.class,
                () -> controller.getAttedanceSummary(20L, principal,
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void employeeHistoryAllowsSelf() {
        UserPrincipal principal = principal(1L, 10L);
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);
        when(attendanceService.getEmployeeAttendance(10L, start, end)).thenReturn(List.of());

        controller.getEmployeeAttendance(10L, principal, start, end);

        verify(attendanceService).getEmployeeAttendance(10L, start, end);
    }

    @Test
    void employeeHistoryDeniesOtherEmployeeForNonAdmin() {
        UserPrincipal principal = principal(1L, 10L);

        assertThrows(AccessDeniedException.class,
                () -> controller.getEmployeeAttendance(20L, principal,
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void employeeHistoryAllowsSameOrganisationAdmin() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, 10L);
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);
        when(employeeService.getByIdAndOrg(20L, 1L)).thenReturn(new EmployeeDetailResponse());
        when(attendanceService.getEmployeeAttendance(20L, start, end)).thenReturn(List.of());

        controller.getEmployeeAttendance(20L, principal, start, end);

        verify(attendanceService).getEmployeeAttendance(20L, start, end);
    }

    @Test
    void employeeHistoryDeniesOtherOrganisationAdmin() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, 10L);

        assertThrows(AccessDeniedException.class,
                () -> controller.getEmployeeAttendance(20L, principal,
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
        verifyNoInteractions(attendanceService);
    }

    @Test
    void orgAttendanceDeniesAnotherOrganisation() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, 10L);

        assertThrows(AccessDeniedException.class,
                () -> controller.getOrgAttendanceByDate(2L, principal,
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
        verifyNoInteractions(attendanceService);
    }

    private UserPrincipal principal(Long organisationId, Long employeeId) {
        return principal("EMPLOYEE", organisationId, employeeId);
    }

    private UserPrincipal principal(String role, Long organisationId, Long employeeId) {
        return UserPrincipal.builder()
                .id(99L)
                .systemRole(role)
                .organisationId(organisationId)
                .employeeId(employeeId)
                .build();
    }
}
