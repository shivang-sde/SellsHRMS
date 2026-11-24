package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.common.ApiResponse;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Section;
import com.sellspark.SellsHRMS.dto.organisation.OrganisationDetailDTO;
import com.sellspark.SellsHRMS.service.AnnouncementService;
import com.sellspark.SellsHRMS.service.EmployeeDashboardService;
import com.sellspark.SellsHRMS.service.EmployeeService;
import com.sellspark.SellsHRMS.service.EventService;
import com.sellspark.SellsHRMS.service.HolidayService;
import com.sellspark.SellsHRMS.service.OrganisationService;

@ExtendWith(MockitoExtension.class)
class OrgDashboardRestControllerTest {

    @Mock
    private OrganisationService organisationService;

    @Mock
    private EmployeeService employeeService;

    @Mock
    private EventService eventService;

    @Mock
    private AnnouncementService announcementService;

    @Mock
    private HolidayService holidayService;

    @Mock
    private EmployeeDashboardService employeeDashboardService;

    @InjectMocks
    private OrgDashboardRestController controller;

    @Test
    void getMyDashboardUsesSessionOrganisationAndEmployee() {
        EmployeeDashboardResponse dashboard = emptyDashboard();
        UserPrincipal principal = principal("EMPLOYEE", 1L, 10L);
        when(employeeDashboardService.getDashboard(1L, 10L)).thenReturn(dashboard);

        ResponseEntity<ApiResponse<EmployeeDashboardResponse>> response = controller
                .getMyDashboard(principal);

        assertSame(dashboard, response.getBody().getData());
        verify(employeeDashboardService).getDashboard(1L, 10L);
    }

    @Test
    void getMyDashboardAllowsAdminWithoutEmployeeProfile() {
        EmployeeDashboardResponse dashboard = emptyDashboard();
        UserPrincipal principal = principal("ORG_ADMIN", 1L, null);
        when(employeeDashboardService.getDashboard(eq(1L), isNull())).thenReturn(dashboard);

        ResponseEntity<ApiResponse<EmployeeDashboardResponse>> response = controller
                .getMyDashboard(principal);

        assertSame(dashboard, response.getBody().getData());
        verify(employeeDashboardService).getDashboard(1L, null);
    }

    @Test
    void getMyDashboardDeniesEmployeeWithoutEmployeeProfile() {
        UserPrincipal principal = principal("EMPLOYEE", 1L, null);

        assertThrows(AccessDeniedException.class, () -> controller.getMyDashboard(principal));
        verifyNoInteractions(employeeDashboardService);
    }

    @Test
    void getMyDashboardDeniesMissingOrganisation() {
        UserPrincipal principal = principal("EMPLOYEE", null, 10L);

        assertThrows(AccessDeniedException.class, () -> controller.getMyDashboard(principal));
        verifyNoInteractions(employeeDashboardService);
    }

    @Test
    void orgDashboardDeniesEmployeeEvenForOwnOrganisation() {
        UserPrincipal principal = principal("EMPLOYEE", 1L, 10L);

        assertThrows(AccessDeniedException.class,
                () -> controller.getDashboardData(1L, principal));
        verifyNoInteractions(employeeService, holidayService, eventService, announcementService);
    }

    @Test
    void orgDashboardDeniesOrgAdminAccessingAnotherOrganisation() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, null);

        assertThrows(AccessDeniedException.class,
                () -> controller.getDashboardData(2L, principal));
        verifyNoInteractions(employeeService, holidayService, eventService, announcementService);
    }

    @Test
    void orgDashboardAllowsOrgAdminForOwnOrganisation() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, null);
        stubEmptyOrgDashboard();

        ResponseEntity<?> response = controller.getDashboardData(1L, principal);

        assertEquals(true, ((Map<?, ?>) response.getBody()).get("success"));
        verify(employeeService).findUpcomingBirthdays(eq(1L), any(LocalDate.class), any(LocalDate.class));
    }

    @Test
    void orgDashboardAllowsSuperAdminForAnyOrganisation() {
        UserPrincipal principal = principal("SUPER_ADMIN", 9L, null);
        stubEmptyOrgDashboard();

        ResponseEntity<?> response = controller.getDashboardData(2L, principal);

        assertEquals(true, ((Map<?, ?>) response.getBody()).get("success"));
        verify(employeeService).findUpcomingBirthdays(eq(2L), any(LocalDate.class), any(LocalDate.class));
    }

    @Test
    void orgStatsDeniesOrgAdminAccessingAnotherOrganisation() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, null);

        assertThrows(AccessDeniedException.class,
                () -> controller.getOrgStats(2L, principal));
        verifyNoInteractions(organisationService);
    }

    @Test
    void orgStatsAllowsOrgAdminForOwnOrganisation() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, null);
        OrganisationDetailDTO details = OrganisationDetailDTO.builder().id(1L).name("Acme").build();
        when(organisationService.getOrganisationDetailsById(1L)).thenReturn(details);

        ResponseEntity<ApiResponse<OrganisationDetailDTO>> response = controller
                .getOrgStats(1L, principal);

        assertSame(details, response.getBody().getData());
    }

    private void stubEmptyOrgDashboard() {
        when(employeeService.findUpcomingBirthdays(any(Long.class), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(employeeService.findUpcomingWorkAnniversaries(any(Long.class), any(LocalDate.class),
                any(LocalDate.class))).thenReturn(List.of());
        when(holidayService.getUpcomingHolidays(any(Long.class), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(eventService.getUpcomingEvents(any(Long.class))).thenReturn(List.of());
        when(announcementService.getActiveAnnouncements(any(Long.class))).thenReturn(List.of());
    }

    private UserPrincipal principal(String role, Long organisationId, Long employeeId) {
        return UserPrincipal.builder()
                .id(99L)
                .systemRole(role)
                .organisationId(organisationId)
                .employeeId(employeeId)
                .build();
    }

    private EmployeeDashboardResponse emptyDashboard() {
        return new EmployeeDashboardResponse(
                Section.empty("No birthdays."),
                Section.empty("No anniversaries."),
                Section.empty("No holidays."),
                Section.empty("No events."),
                Section.empty("No announcements."),
                Section.empty("No reminders."),
                Section.empty("No attendance."),
                Section.empty("No leave balances."),
                Section.empty("No pending leaves."),
                Section.empty("No payslip."),
                Section.empty("No tasks."));
    }
}
