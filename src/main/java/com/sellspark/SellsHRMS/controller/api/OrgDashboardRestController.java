package com.sellspark.SellsHRMS.controller.api;

import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.common.ApiResponse;
import com.sellspark.SellsHRMS.dto.dashboard.DashboardDataDTO;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse;
import com.sellspark.SellsHRMS.dto.organisation.OrganisationDetailDTO;
import com.sellspark.SellsHRMS.service.AnnouncementService;
import com.sellspark.SellsHRMS.service.EmployeeDashboardService;
import com.sellspark.SellsHRMS.service.EmployeeService;
import com.sellspark.SellsHRMS.service.EventService;
import com.sellspark.SellsHRMS.service.HolidayService;
import com.sellspark.SellsHRMS.service.OrganisationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Slf4j
public class OrgDashboardRestController {

    private final OrganisationService organisationService;
    private final EmployeeService employeeService;
    private final EventService eventService;
    private final AnnouncementService announcementService;
    private final HolidayService holidayService;
    private final EmployeeDashboardService employeeDashboardService;

    @GetMapping("/me")
    @PreAuthorize("hasAnyAuthority('EMPLOYEE','ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<EmployeeDashboardResponse>> getMyDashboard(
            @AuthenticationPrincipal UserPrincipal principal) {

        if (principal == null || principal.getOrganisationId() == null) {
            throw new AccessDeniedException("An organisation account is required");
        }
        if ("EMPLOYEE".equals(principal.getSystemRole()) && principal.getEmployeeId() == null) {
            throw new AccessDeniedException("An employee profile is required");
        }

        EmployeeDashboardResponse dashboard = employeeDashboardService.getDashboard(
                principal.getOrganisationId(), principal.getEmployeeId());
        return ResponseEntity.ok(ApiResponse.ok("Dashboard fetched successfully", dashboard));
    }

    @GetMapping("/org/{orgId}")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<?> getDashboardData(@PathVariable Long orgId,
            @AuthenticationPrincipal UserPrincipal principal) {

        requireOrgAccess(principal, orgId);

        log.info("Fetching dashboard data for organisation {}", orgId);
        LocalDate today = LocalDate.now();
        LocalDate weekEnd = today.plusDays(7);

        DashboardDataDTO dashboard = DashboardDataDTO.builder()
                .birthdays(employeeService.findUpcomingBirthdays(orgId, today, weekEnd))
                .anniversaries(employeeService.findUpcomingWorkAnniversaries(orgId, today, weekEnd))
                .holidays(holidayService.getUpcomingHolidays(orgId, today, weekEnd))
                .events(eventService.getUpcomingEvents(orgId))
                .announcements(announcementService.getActiveAnnouncements(orgId))
                .build();

        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", dashboard));
    }

    @GetMapping("/org/{orgId}/details")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<OrganisationDetailDTO>> getOrgStats(@PathVariable Long orgId,
            @AuthenticationPrincipal UserPrincipal principal) {

        requireOrgAccess(principal, orgId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Organisation details fetched successfully",
                organisationService.getOrganisationDetailsById(orgId)));
    }

    private void requireOrgAccess(UserPrincipal principal, Long orgId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean admin = "ORG_ADMIN".equals(principal.getSystemRole())
                || "SUPER_ADMIN".equals(principal.getSystemRole());
        if (!admin) {
            throw new AccessDeniedException("Organisation dashboard access denied");
        }
        if (!"SUPER_ADMIN".equals(principal.getSystemRole())
                && !Objects.equals(orgId, principal.getOrganisationId())) {
            throw new AccessDeniedException("Organisation dashboard access denied");
        }
    }

}
