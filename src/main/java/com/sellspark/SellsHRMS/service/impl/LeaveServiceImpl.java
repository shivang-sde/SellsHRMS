package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.dto.leave.*;
import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.exception.InvalidDateRangeException;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.exception.leave.LeaveTypeNotFoundException;
import com.sellspark.SellsHRMS.exception.leave.OverlappingLeaveException;
import com.sellspark.SellsHRMS.exception.organisation.OrganisationNotFoundException;
import com.sellspark.SellsHRMS.notification.enums.TargetRole;
import com.sellspark.SellsHRMS.notification.event.NotificationEventData;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.repository.*;
import com.sellspark.SellsHRMS.service.AttendanceLeaveSyncService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;
import com.sellspark.SellsHRMS.util.LeaveBalanceCalculator;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@AllArgsConstructor
@Transactional
@Slf4j
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRepository leaveRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final HolidayRepository holidayRepository;

    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;

    private final OrganisationAdminRepository orgAdminRepo;
    private final OrganisationRepository organisationRepository;
    private final OrganisationPolicyRepository organisationPolicyRepository;
    private final EmployeeLeaveBalanceRepository balanceRepository;

    private final LeaveBalanceCalculator leaveBalanceCalculator;
    private final EmployeeHierarchyUtil employeeHierarchyUtil;
    private final NotificationEventPublisher notificationEventPublisher;
    private final AttendanceLeaveSyncService attendanceLeaveSyncService;
    private final LeaveBalanceGuard balanceGuard;
    private final Clock clock;

    @Override
    public LeaveResponseDTO applyLeave(Long orgId, Long employeeId, LeaveRequestDTO request) {
        log.info("Employee {} applying leave for org {} with request: {}", employeeId, orgId, request);

        Employee emp = employeeRepository.findByIdAndDeletedFalse(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));

        LeaveType leaveType = leaveTypeRepository.findByIdAndOrganisation(request.getLeaveTypeId(), org)
                .orElseThrow(() -> new ResourceNotFoundException("LeaveType", "id", request.getLeaveTypeId()));

        validateLeaveDates(request.getStartDate(), request.getEndDate());

        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisation(org)
                .orElseThrow(() -> new ResourceNotFoundException("OrganisationPolicy", "organisationId", orgId));

        double days = calculateLeaveDays(request, orgId, leaveType);

        validateLeaveAgainstTypePolicy(emp, leaveType, request, days, policy);

        // Target the balance row for the leave's own date, never "the current year".
        String leaveYear = getLeaveYearForDate(orgId, request.getStartDate());
        if (leaveYear == null || leaveYear.isBlank()) {
            throw new IllegalStateException("leaveYear must be set");
        }
        LocalDate leaveYearStart = getLeaveYearStartDate(orgId, leaveYear);

        log.info("Validating leave balance for emp={}, type={}, leaveYear={}", emp.getId(), leaveType.getId(),
                leaveYear);

        // Use dynamic calculator
        leaveBalanceCalculator.validateLeaveRequest(emp, leaveType, days, leaveYear, leaveYearStart);

        boolean overlapExists = leaveRepository.existsOverlappingLeave(
                employeeId,
                request.getStartDate(),
                request.getEndDate(),
                List.of(Leave.LeaveStatus.PENDING, Leave.LeaveStatus.APPROVE));

        if (overlapExists) {
            // Load overlapping leaves only if broad overlap detected
            List<Leave> overlaps = leaveRepository.findOverlappingLeaves(
                    employeeId,
                    request.getStartDate(),
                    request.getEndDate());

            boolean conflict = overlaps.stream().anyMatch(existing -> {
                // Case 1: exact same single-day range
                if (existing.getStartDate().equals(request.getStartDate()) &&
                        existing.getEndDate().equals(request.getEndDate())) {

                    // Both are half-day → check halves
                    if (request.getStartDayBreakdown() != null && existing.getStartDayBreakdown() != null) {
                        // Allow only opposite halves on the same day
                        Leave.DayBreakdown requestBreakdown = Leave.DayBreakdown
                                .valueOf(request.getStartDayBreakdown());
                        return !(!requestBreakdown.equals(existing.getStartDayBreakdown())
                                && requestBreakdown != Leave.DayBreakdown.FULL_DAY
                                && existing.getStartDayBreakdown() != Leave.DayBreakdown.FULL_DAY);
                    }
                    // If either is full day, it’s an overlap
                    return true;
                }

                // Case 2: multi-day overlap (any range intersection)
                return !(request.getEndDate().isBefore(existing.getStartDate()) ||
                        request.getStartDate().isAfter(existing.getEndDate()));
            });

            if (conflict) {
                // throw new RuntimeException(
                // "You already have a leave applied during this period (including half-day)."
                // );
                throw new OverlappingLeaveException();
            }
        }

        // I4: even if the broad overlap check above missed it (for example two
        // half-days), never insert next to an APPROVE leave of the same type.
        if (leaveRepository.existsOverlappingApprovedLeave(employeeId, leaveType.getId(),
                request.getStartDate(), request.getEndDate(), null)) {
            throw new OverlappingLeaveException();
        }

        Leave leave = Leave.builder()
                .organisation(org)
                .employee(emp)
                .leaveType(leaveType)
                .startDate(request.getStartDate())
                .startDayBreakdown(Leave.DayBreakdown.valueOf(request.getStartDayBreakdown()))
                .endDate(request.getEndDate())
                .endDayBreakdown(Leave.DayBreakdown.valueOf(request.getEndDayBreakdown()))
                .leaveDays(days)
                .reason(request.getReason())
                .leaveStatus(Leave.LeaveStatus.PENDING)
                .appliedOn(LocalDate.now(clock))
                .source(Leave.LeaveSource.EMPLOYEE_APPLY)
                .leaveYear(leaveYear)
                .build();

        assertLeaveReadyToSave(leave);
        leaveRepository.save(leave);

        List<String> ccEmail = List.of(orgAdminRepo.findByOrganisation_Id(orgId).getEmail());

        notificationEventPublisher.publish(
                NotificationEventData.builder()
                        .orgId(orgId)
                        .eventCode("LEAVE_APPLIED")
                        .targetRole(TargetRole.MANAGER)
                        .ccEmails(ccEmail)
                        .recipientEmail(emp.getReportingTo() != null ? emp.getReportingTo().getEmail()
                                : org.getOrgAdmin().getEmail())
                        .recipientName(emp.getReportingTo() != null ? emp.getReportingTo().getFullName()
                                : org.getOrgAdmin().getFullName())
                        .templateVariables(Map.of(
                                "recipientName", emp.getReportingTo() != null ? emp.getReportingTo().getFullName()
                                        : org.getOrgAdmin().getFullName(),
                                "employeeName", emp.getFullName(),
                                "startDate", request.getStartDate(),
                                "endDate", request.getEndDate(),
                                "leaveDays", String.valueOf(days),
                                "reason", request.getReason()))
                        .build());
        return toResponseDTO(leave);
    }

    @Override
    public LeaveResponseDTO updateLeave(Long leaveId, LeaveRequestDTO leave, Long employeeId, Long orgId) {
        Leave existingLeave = leaveRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        if (existingLeave.getLeaveYear() == null || existingLeave.getLeaveYear().isBlank()) {
            throw new IllegalStateException("Leave " + leaveId + " has no leaveYear; it cannot be edited safely.");
        }
        if (existingLeave.getLeaveStatus() != Leave.LeaveStatus.PENDING) {
            if (existingLeave.getLeaveStatus() == Leave.LeaveStatus.CANCELED) {
                throw new InvalidOperationException(
                        "This leave was modified concurrently. Please refresh and try again.");
            }
            throw new InvalidOperationException("Only pending leaves can be edited.");
        }

        boolean overlapExists = leaveRepository.existsOverlappingLeave(
                employeeId,
                leave.getStartDate(),
                leave.getEndDate(),
                List.of(Leave.LeaveStatus.PENDING, Leave.LeaveStatus.APPROVE));

        if (overlapExists) {
            List<Leave> overlaps = leaveRepository.findOverlappingLeaves(
                    employeeId,
                    leave.getStartDate(),
                    leave.getEndDate());

            boolean conflict = overlaps.stream()
                    .filter(l -> !l.getId().equals(leaveId)) // exclude same leave
                    .anyMatch(existing -> {
                        // Case 1: exact same single-day range
                        if (existing.getStartDate().equals(leave.getStartDate()) &&
                                existing.getEndDate().equals(leave.getEndDate())) {

                            if (leave.getStartDayBreakdown() != null && existing.getStartDayBreakdown() != null) {
                                Leave.DayBreakdown requestBreakdown = Leave.DayBreakdown
                                        .valueOf(leave.getStartDayBreakdown());
                                return !(!requestBreakdown.equals(existing.getStartDayBreakdown())
                                        && requestBreakdown != Leave.DayBreakdown.FULL_DAY
                                        && existing.getStartDayBreakdown() != Leave.DayBreakdown.FULL_DAY);
                            }
                            return true;
                        }

                        // Case 2: multi-day overlap
                        return !(leave.getEndDate().isBefore(existing.getStartDate()) ||
                                leave.getStartDate().isAfter(existing.getEndDate()));
                    });

            if (conflict) {
                throw new OverlappingLeaveException();
            }
        }

        double leaveDays = calculateLeaveDays(leave, orgId, existingLeave.getLeaveType());
        double calendarDays = ChronoUnit.DAYS.between(leave.getStartDate(), leave.getEndDate()) + 1;
        if (leaveDays <= 0 || leaveDays > calendarDays
                || Math.abs(leaveDays * 2 - Math.rint(leaveDays * 2)) > 1e-9) {
            throw new IllegalStateException("Computed leave days " + leaveDays
                    + " are inconsistent with date range " + leave.getStartDate() + ".." + leave.getEndDate());
        }
        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisationId(orgId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("OrganisationPolicy", "organisationId", orgId));
        validateLeaveAgainstTypePolicy(
                existingLeave.getEmployee(), existingLeave.getLeaveType(), leave, leaveDays, policy,
                existingLeave.getLeaveYear());

        Leave refetched = leaveRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        if (refetched.getLeaveStatus() != Leave.LeaveStatus.PENDING) {
            throw new InvalidOperationException(
                    "This leave was modified concurrently. Please refresh and try again.");
        }

        cancelLeave(existingLeave.getId(), employeeId, orgId);

        // Prove the cancellation is visible in the same transaction before a
        // replacement is created; otherwise two PENDING leaves could survive.
        Leave canceled = leaveRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        if (canceled.getLeaveStatus() != Leave.LeaveStatus.CANCELED) {
            throw new IllegalStateException("Leave " + leaveId + " was not canceled before replacement.");
        }

        Leave replacement = Leave.builder()
                .organisation(existingLeave.getOrganisation())
                .employee(existingLeave.getEmployee())
                .leaveType(existingLeave.getLeaveType())
                .startDate(leave.getStartDate())
                .startDayBreakdown(Leave.DayBreakdown.valueOf(leave.getStartDayBreakdown()))
                .endDate(leave.getEndDate())
                .endDayBreakdown(Leave.DayBreakdown.valueOf(leave.getEndDayBreakdown()))
                .leaveDays(leaveDays)
                .reason(leave.getReason())
                .leaveStatus(Leave.LeaveStatus.PENDING)
                .appliedOn(LocalDate.now(clock))
                .source(existingLeave.getSource())
                .leaveYear(existingLeave.getLeaveYear())
                .build();

        return toResponseDTO(leaveRepository.save(replacement));
    }

    @Override
    public void cancelLeave(Long leaveId, Long employeeId, Long orgId) {
        Leave leave = leaveRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        // Idempotency guard: a CANCELED leave was already reversed, so cancelling it
        // again must not reverse the balance a second time.
        if (leave.getLeaveStatus() == Leave.LeaveStatus.CANCELED) {
            log.debug("Leave {} already canceled; skipping reversal", leaveId);
            return;
        }
        boolean wasApproved = leave.getLeaveStatus() == Leave.LeaveStatus.APPROVE;
        if (wasApproved) {
            // Rollback balance against the leave's own year, never "the current year".
            String ly = leave.getLeaveYear();
            if (ly == null || ly.isBlank()) {
                throw new IllegalStateException("Leave " + leaveId + " has no leaveYear; cannot reverse its balance.");
            }
            EmployeeLeaveBalance bal = balanceRepository
                    .findByEmployeeAndLeaveTypeAndLeaveYearForUpdate(leave.getEmployee(), leave.getLeaveType(), ly)
                    .orElseThrow(() -> new ResourceNotFoundException("EmployeeLeaveBalance", "employee code",
                            leave.getEmployee().getEmployeeCode()));
            bal.setAvailed(bal.getAvailed() - leave.getLeaveDays());
            bal.setClosingBalance(bal.getClosingBalance() + leave.getLeaveDays());
            bal.setLastUpdatedOn(LocalDateTime.now(clock));
            balanceRepository.save(bal);
        } else if (leave.getLeaveStatus() != Leave.LeaveStatus.PENDING) {
            throw new InvalidOperationException("Only pending or approved leaves can be canceled.");
        }

        leave.setLeaveStatus(Leave.LeaveStatus.CANCELED);
        leaveRepository.save(leave);

        if (wasApproved) {
            assertBalanceMatchesApprovedLeaves(leave);
        }
    }

    @Override
    public LeaveResponseDTO approveLeave(Long leaveId, Long approverId, String remarks, Long orgId) {
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            com.sellspark.SellsHRMS.config.UserPrincipal principal = (com.sellspark.SellsHRMS.config.UserPrincipal) auth
                    .getPrincipal();
            if ("SUPER_ADMIN".equals(principal.getSystemRole())) {
                throw new InvalidOperationException(
                        "SUPER_ADMIN cannot approve or reject leaves. It requires an employee account.");
            }
        }
        log.info("Approving leave for leaveId: {}, approverId: {}, remarks: {}, orgId: {}", leaveId, approverId,
                remarks, orgId);
        Leave leave = leaveRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        if (leave.getLeaveStatus() != Leave.LeaveStatus.PENDING)
            throw new InvalidOperationException("Only pending leaves can be approved.");

        validateLeaveYearMatchesStartDate(leave);
        requireNoApprovedOverlap(leave);
        requireBalanceRow(leave);

        User approver = userRepository.findById(approverId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));

        leave.setLeaveStatus(Leave.LeaveStatus.APPROVE);
        leave.setApprovedBy(approver);
        leave.setApprovedOn(LocalDate.now(clock));
        leave.setApproverRemarks(remarks);

        leaveRepository.save(leave);
        String leaveYear = leave.getLeaveYear();
        LocalDate leaveYearStart = getLeaveYearStartDate(orgId, leaveYear);
        leaveBalanceCalculator.validateLeaveRequest(
                leave.getEmployee(),
                leave.getLeaveType(),
                leave.getLeaveDays(),
                leaveYear,
                leaveYearStart);

        updateBalanceOnApproval(leave);
        assertBalanceMatchesApprovedLeaves(leave);
        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        List<String> ccEmail = List.of(orgAdminRepo.findByOrganisation_Id(orgId).getEmail());

        notificationEventPublisher.publish(
                NotificationEventData.builder()
                        .orgId(orgId)
                        .eventCode("LEAVE_APPROVED")
                        .ccEmails(ccEmail)
                        .targetRole(TargetRole.EMPLOYEE)
                        .recipientEmail(leave.getEmployee().getEmail())
                        .recipientName(leave.getEmployee().getFullName())
                        .templateVariables(Map.of(
                                "employeeName", leave.getEmployee().getFirstName(),
                                "approver",
                                approver.getEmployee() != null ? approver.getEmployee().getFullName()
                                        : approver.getSystemRole().toString(),
                                "leaveDays", leave.getLeaveDays().toString(),
                                "remarks", remarks != null ? remarks : "No remarks"))
                        .build());
        return toResponseDTO(leave);
    }

    @Override
    public Leave approveLeaveAndReturn(Long leaveId, Long approverId, String remarks, Long orgId) {
        // Same role guard as approveLeave.
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            com.sellspark.SellsHRMS.config.UserPrincipal principal = (com.sellspark.SellsHRMS.config.UserPrincipal) auth
                    .getPrincipal();
            if ("SUPER_ADMIN".equals(principal.getSystemRole())) {
                throw new InvalidOperationException(
                        "SUPER_ADMIN cannot approve or reject leaves. It requires an employee account.");
            }
        }
        log.info("Approving leave (no sync/notification) for leaveId: {}, approverId: {}, orgId: {}", leaveId,
                approverId, orgId);
        Leave leave = leaveRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        if (leave.getLeaveStatus() != Leave.LeaveStatus.PENDING) {
            throw new InvalidOperationException("Only pending leaves can be approved.");
        }

        validateLeaveYearMatchesStartDate(leave);
        requireNoApprovedOverlap(leave);
        requireBalanceRow(leave);

        User approver = userRepository.findById(approverId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", approverId));

        leave.setLeaveStatus(Leave.LeaveStatus.APPROVE);
        leave.setApprovedBy(approver);
        leave.setApprovedOn(LocalDate.now(clock));
        leave.setApproverRemarks(remarks);

        leaveRepository.save(leave);
        String leaveYear = leave.getLeaveYear();
        LocalDate leaveYearStart = getLeaveYearStartDate(orgId, leaveYear);
        leaveBalanceCalculator.validateLeaveRequest(
                leave.getEmployee(),
                leave.getLeaveType(),
                leave.getLeaveDays(),
                leaveYear,
                leaveYearStart);

        // Exactly one balance deduction; no attendance sync and no notification here.
        updateBalanceOnApproval(leave);
        assertBalanceMatchesApprovedLeaves(leave);
        return leave;
    }

    @Override
    public LeaveRequestDTO rejectLeave(Long leaveId, Long approverId, String remarks, Long orgId) {
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            com.sellspark.SellsHRMS.config.UserPrincipal principal = (com.sellspark.SellsHRMS.config.UserPrincipal) auth
                    .getPrincipal();
            if ("SUPER_ADMIN".equals(principal.getSystemRole())) {
                throw new InvalidOperationException(
                        "SUPER_ADMIN cannot approve or reject leaves. It requires an employee account.");
            }
        }
        Leave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", leaveId));
        if (leave.getLeaveStatus() != Leave.LeaveStatus.PENDING)
            throw new InvalidOperationException("Only pending leaves can be rejected.");

        User approver = userRepository.findById(approverId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", approverId));

        leave.setLeaveStatus(Leave.LeaveStatus.REJECTED);
        leave.setApprovedBy(approver);
        leave.setApprovedOn(LocalDate.now(clock));
        leave.setApproverRemarks(remarks);

        leaveRepository.save(leave);
        List<String> ccEmail = List.of(orgAdminRepo.findByOrganisation_Id(orgId).getEmail());

        notificationEventPublisher.publish(
                NotificationEventData.builder()
                        .orgId(orgId)
                        .eventCode("LEAVE_REJECTED")
                        .ccEmails(ccEmail)
                        .targetRole(TargetRole.EMPLOYEE)
                        .recipientEmail(leave.getEmployee().getEmail())
                        .recipientName(leave.getEmployee().getFullName())
                        .templateVariables(Map.of(
                                "employeeName", leave.getEmployee().getFullName(),
                                "approver",
                                approver.getEmployee() != null ? approver.getEmployee().getFullName()
                                        : approver.getSystemRole().toString(),
                                "remarks",
                                leave.getApproverRemarks() != null ? leave.getApproverRemarks() : "No remarks"))
                        .build());
        return toRequestDTO(leave);
    }

    @Override
    public boolean checkLeave(Long employeeId, LocalDate date) {
        return leaveRepository.existsByEmployeeAndDateAndApproved(employeeId, date);
    }

    @Override
    public LeaveResponseDTO getLeaveById(Long id, Long orgId) {
        Leave leave = leaveRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave", "id", id));
        return toResponseDTO(leave);
    }

    public List<LeaveResponseDTO> findVisibleLeaves(Long orgId, Long empId) {
        // Get subordinates recursively
        Set<Long> subordinateIds = employeeHierarchyUtil.getAllSubordinateIds(empId);

        List<Leave> leaves = leaveRepository.findByOrganisationIdAndEmployeeIdIn(orgId, subordinateIds);

        return leaves.stream().map(leave -> {
            LeaveResponseDTO dto = toResponseDTO(leave);
            dto.setCanApprove(true); // always true since they’re subordinates
            return dto;
        }).toList();
    }

    @Override
    public List<LeaveResponseDTO> getAllLeaves(Long orgId, Long empId) {
        List<Leave> allLeaves = leaveRepository.findByOrganisationId(orgId);
        return resolveFilteredLeaves(allLeaves, empId);
    }

    @Override
    public List<LeaveResponseDTO> getEmployeeLeaves(Long employeeId, String leaveYear) {
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        LocalDate start = getLeaveYearStartDate(emp.getOrganisation().getId());
        LocalDate end = getLeaveYearEndDate(emp.getOrganisation().getId());

        List<Leave> leaves = leaveRepository.findByEmployeeAndDateRange(emp.getId(), start, end);
        return leaves.stream().map(this::toResponseDTO).toList();
    }

    @Override
    public List<LeaveResponseDTO> getPendingLeaves(Long orgId, Long empId) {
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));
        List<Leave> pending = leaveRepository.findByOrganisationAndLeaveStatus(org, Leave.LeaveStatus.PENDING);
        return resolveFilteredLeaves(pending, empId);
    }

    @Override
    public List<LeaveResponseDTO> getLeavesByStatus(Long orgId, Long empId, String status) {
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));
        List<Leave> leaves = leaveRepository.findByOrganisationAndLeaveStatus(org, Leave.LeaveStatus.valueOf(status));
        return resolveFilteredLeaves(leaves, empId);
    }

    @Override
    public List<LeaveResponseDTO> getLeavesBetweenDates(Long orgId, Long empId, LocalDate from, LocalDate to) {
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));
        List<Leave> leaves = leaveRepository.findLeavesBetweenDates(org, from, to);
        return resolveFilteredLeaves(leaves, empId);
    }

    /**
     * Resolves which leaves to return based on the current principal's authority:
     * - ORG_ADMIN / SUPER_ADMIN / EMPLOYEE_VIEW_ALL → full list
     * - EMPLOYEE_VIEW_TEAM → only subordinates of the given empId
     * - otherwise → empty list
     */
    private List<LeaveResponseDTO> resolveFilteredLeaves(List<Leave> leaves, Long empId) {
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return java.util.Collections.emptyList();
        }
        com.sellspark.SellsHRMS.config.UserPrincipal principal = (com.sellspark.SellsHRMS.config.UserPrincipal) auth
                .getPrincipal();

        boolean isAdmin = "ORG_ADMIN".equals(principal.getSystemRole())
                || "SUPER_ADMIN".equals(principal.getSystemRole());

        if (isAdmin || principal.hasAnyPermission("EMPLOYEE_VIEW_ALL")) {
            return leaves.stream().map(this::toResponseDTO).toList();
        } else if (principal.hasAnyPermission("EMPLOYEE_VIEW_TEAM")) {
            // Determine effective empId: prefer session-passed empId, fallback to principal
            Long resolvedEmpId = (empId != null) ? empId : principal.getEmployeeId();
            if (resolvedEmpId == null) {
                return java.util.Collections.emptyList();
            }
            Set<Long> subordinateIds = employeeHierarchyUtil.getAllSubordinateIds(resolvedEmpId);
            return leaves.stream()
                    .filter(l -> l.getEmployee() != null && subordinateIds.contains(l.getEmployee().getId()))
                    .map(this::toResponseDTO)
                    .toList();
        }
        return java.util.Collections.emptyList();
    }

    @Override
    public EmployeeLeaveBalance getEmployeeLeaveBalance(Long employeeId, Long leaveTypeId, String ly) {
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        LeaveType type = leaveTypeRepository.findById(leaveTypeId)
                .orElseThrow(() -> new LeaveTypeNotFoundException(leaveTypeId));
        return balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(emp, type, ly)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No leave balance is available for this employee and leave type for the selected leave year."));
    }

    @Override
    public List<EmployeeLeaveBalanceDTO> getEmployeeAllBalances(Long employeeId, String leaveYear) {
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        return balanceRepository.findByEmployeeAndLeaveYear(emp, leaveYear)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public List<EmployeeLeaveBalanceDTO> getOrgEmployeeLeaveBalances(Long orgId, String leaveYear) {
        List<EmployeeLeaveBalance> balances;
        if (leaveYear != null && !leaveYear.isBlank()) {
            balances = balanceRepository.findByOrganisationIdAndLeaveYearAndLeaveType_IsActiveTrue(orgId, leaveYear);
        } else {
            balances = balanceRepository.findByOrganisationIdAndLeaveType_IsActiveTrue(orgId);
        }

        return balances.stream()
                .map(b -> {
                    String employeeName = "N/A";
                    String employeeCode = "N/A";
                    String departmentName = "-";
                    Long employeeId = null;
                    if (b.getEmployee() != null) {
                        employeeId = b.getEmployee().getId();
                        employeeName = (b.getEmployee().getFirstName() != null ? b.getEmployee().getFirstName() : "")
                                + (b.getEmployee().getLastName() != null ? " " + b.getEmployee().getLastName() : "");
                        employeeName = employeeName.trim().isEmpty() ? "N/A" : employeeName.trim();
                        employeeCode = b.getEmployee().getEmployeeCode() != null ? b.getEmployee().getEmployeeCode()
                                : "N/A";
                        if (b.getEmployee().getDepartment() != null) {
                            departmentName = b.getEmployee().getDepartment().getName() != null
                                    ? b.getEmployee().getDepartment().getName()
                                    : "-";
                        }
                    }

                    Long leaveTypeId = null;
                    String leaveTypeName = "N/A";
                    Boolean isPaid = false;
                    if (b.getLeaveType() != null) {
                        leaveTypeId = b.getLeaveType().getId();
                        leaveTypeName = b.getLeaveType().getName() != null ? b.getLeaveType().getName() : "N/A";
                        isPaid = b.getLeaveType().getIsPaid() != null ? b.getLeaveType().getIsPaid() : false;
                    }

                    return EmployeeLeaveBalanceDTO.builder()
                            .id(b.getId())
                            .employeeId(employeeId)
                            .employeeName(employeeName)
                            .employeeCode(employeeCode)
                            .departmentName(departmentName)
                            .leaveTypeId(leaveTypeId)
                            .leaveTypeName(leaveTypeName)
                            .isPaid(isPaid)
                            .leaveYear(b.getLeaveYear())
                            .openingBalance(b.getOpeningBalance() != null ? b.getOpeningBalance() : 0.0)
                            .accrued(b.getAccrued() != null ? b.getAccrued() : 0.0)
                            .availed(b.getAvailed() != null ? b.getAvailed() : 0.0)
                            .carriedForward(b.getCarriedForward() != null ? b.getCarriedForward() : 0.0)
                            .encashed(b.getEncashed() != null ? b.getEncashed() : 0.0)
                            .closingBalance(b.getClosingBalance() != null ? b.getClosingBalance() : 0.0)
                            .build();
                })
                .toList();
    }

    @Override
    public void initializeLeaveBalancesForEmployee(Long employeeId, Long orgId, String leaveYear) {
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));

        List<LeaveType> leaveTypes = leaveTypeRepository.findByOrganisationAndIsActiveTrue(org);
        if (leaveTypes == null)
            return;

        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisation(org)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));

        for (LeaveType type : leaveTypes) {
            if (emp.isOnProbation() && !type.getAvailableDuringProbation()) {
                continue;
            }

            if (type.getApplicableGender() != LeaveType.ApplicableGender.ALL
                    && !type.getApplicableGender().name().equalsIgnoreCase(emp.getGender().name())) {
                continue;
            }

            balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(emp, type, leaveYear)
                    .orElseGet(() -> {
                        double opening = calculateProratedBalance(emp.getDateOfJoining(), type, policy);
                        EmployeeLeaveBalance bal = EmployeeLeaveBalance.builder()
                                .employee(emp)
                                .organisation(org)
                                .leaveType(type)
                                .leaveYear(leaveYear)
                                .openingBalance(opening)
                                .closingBalance(opening)
                                .lastUpdatedOn(LocalDateTime.now())
                                .build();
                        return balanceRepository.save(bal);
                    });
        }
    }

    @Override
    public double calculateProratedBalance(LocalDate joiningDate, LeaveType type, OrganisationPolicy policy) {
        if (type.getAnnualLimit() == null)
            return 0.0;

        LocalDate lyStart = getLeaveYearStartDate(policy.getOrganisation().getId());
        if (joiningDate.isBefore(lyStart))
            return type.getAnnualLimit();

        long monthsRemaining = ChronoUnit.MONTHS.between(
                YearMonth.from(joiningDate),
                YearMonth.from(lyStart.plusYears(1)));
        monthsRemaining = Math.max(0, Math.min(12, monthsRemaining));

        return (type.getAnnualLimit() / 12.0) * monthsRemaining;
    }

    @Override
    public LocalDate getFYStartDate(Long orgId) {
        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisationId(orgId)
                .orElseThrow(() -> new ResourceNotFoundException("OrganisationPolicy", "organisationId", orgId));

        // Default FY start month = April (4)
        int startMonth = Optional.ofNullable(policy.getFinancialYearStartMonth()).orElse(4);

        LocalDate today = LocalDate.now(clock);
        int startYear = (today.getMonthValue() >= startMonth) ? today.getYear() : today.getYear() - 1;

        return LocalDate.of(startYear, startMonth, 1);
    }

    @Override
    public LocalDate getFYEndDate(Long orgId) {
        return getFYStartDate(orgId).plusYears(1).minusDays(1);
    }

    @Override
    public LocalDate getLeaveYearStartDate(Long orgId) {
        int startMonth = getLeaveYearStartMonth(orgId);
        LocalDate today = LocalDate.now(clock);
        int startYear = (today.getMonthValue() >= startMonth) ? today.getYear() : today.getYear() - 1;

        return LocalDate.of(startYear, startMonth, 1);
    }

    @Override
    public String getLeaveYearForDate(Long orgId, LocalDate date) {
        LocalDate lyStart = getLeaveYearStartDate(orgId);
        while (date.isBefore(lyStart)) {
            lyStart = lyStart.minusYears(1);
        }
        LocalDate lyEnd = lyStart.plusYears(1).minusDays(1);
        while (date.isAfter(lyEnd)) {
            lyStart = lyStart.plusYears(1);
            lyEnd = lyStart.plusYears(1).minusDays(1);
        }
        return formatLeaveYear(lyStart);
    }

    private LocalDate getLeaveYearStartDate(Long orgId, String leaveYear) {
        int startYear = Integer.parseInt(leaveYear.substring(2, 6));
        return LocalDate.of(startYear, getLeaveYearStartMonth(orgId), 1);
    }

    private int getLeaveYearStartMonth(Long orgId) {
        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisationId(orgId)
                .orElseThrow(() -> new ResourceNotFoundException("OrganisationPolicy", "organisationId", orgId));
        return Optional.ofNullable(policy.getLeaveYearStartMonth())
                .orElse(Optional.ofNullable(policy.getFinancialYearStartMonth()).orElse(4));
    }

    private String formatLeaveYear(LocalDate leaveYearStart) {
        LocalDate leaveYearEnd = leaveYearStart.plusYears(1).minusDays(1);
        return String.format("LY%d-%02d", leaveYearStart.getYear(), leaveYearEnd.getYear() % 100);
    }

    @Override
    public LocalDate getLeaveYearEndDate(Long orgId) {
        return getLeaveYearStartDate(orgId).plusYears(1).minusDays(1);
    }

    @Override
    public void validateLeaveAgainstTypePolicy(Employee emp, LeaveType type, LeaveRequestDTO req, double days,
            OrganisationPolicy policy) {
        Long orgId = emp.getOrganisation().getId();
        validateLeaveAgainstTypePolicy(emp, type, req, days, policy,
                getLeaveYearForDate(orgId, req.getStartDate()));
    }

    private void validateLeaveAgainstTypePolicy(Employee emp, LeaveType type, LeaveRequestDTO req, double days,
            OrganisationPolicy policy, String leaveYear) {
        // 1️⃣ Gender applicability
        if (type.getApplicableGender() != LeaveType.ApplicableGender.ALL &&
                !emp.getGender().toString().equalsIgnoreCase(type.getApplicableGender().name())) {
            throw new InvalidOperationException("This leave type is not applicable to your gender.");
        }

        if (Boolean.TRUE.equals(type.getAvailableDuringProbation())) {
            // Disallow leave types like maternity/paternity if they exist
            String lowerName = type.getName().toLowerCase();
            if (lowerName.contains("maternity") || lowerName.contains("paternity")) {
                throw new InvalidOperationException("Maternity/Paternity leaves cannot be available during probation.");
            }
        }

        // 2️⃣ Probation restriction
        if (emp.isOnProbation() && !Boolean.TRUE.equals(type.getAvailableDuringProbation())) {
            throw new InvalidOperationException("This leave type is not available during probation.");
        }

        // 3️⃣ Notice period restriction
        if (emp.getServiceStage() == Employee.ServiceStage.NOTICE
                && !Boolean.TRUE.equals(type.getAllowDuringNoticePeriod())) {
            throw new InvalidOperationException("This leave type cannot be availed during notice period.");
        }

        // 4️⃣ Half-day applicability
        if (Boolean.TRUE.equals(req.getIsHalfDay()) && !Boolean.TRUE.equals(type.getAllowHalfDay())) {
            throw new InvalidOperationException("Half-day leave not allowed for this type.");
        }

        // 5️⃣ Consecutive day limit
        if (type.getMaxConsecutiveDays() != null && days > type.getMaxConsecutiveDays()) {
            throw new InvalidOperationException(
                    "You cannot apply more than " + type.getMaxConsecutiveDays() + " consecutive days.");
        }

        // 6️⃣ Requires approval or not
        if (!Boolean.TRUE.equals(type.getRequiresApproval())) {
            log.info("Auto-approval: Leave '{}' does not require manual approval", type.getName());
        }

        // 7️⃣ Include / exclude holidays (handled during day calculation)
        if (!Boolean.TRUE.equals(type.getIncludeHolidaysInLeave())) {
            log.debug("Holidays excluded from leave duration for type: {}", type.getName());
        }

        // 8️⃣ Validity days (for comp-off, special leaves)
        if (type.getValidityDays() != null) {
            LocalDate expiry = req.getStartDate().plusDays(type.getValidityDays());
            if (LocalDate.now(clock).isAfter(expiry)) {
                throw new InvalidOperationException(
                        "This leave type expired after " + type.getValidityDays() + " days of accrual.");
            }
        }

        getEmployeeLeaveBalance(emp.getId(), type.getId(), leaveYear);
        leaveBalanceCalculator.validateLeaveRequest(
                emp, type, days, leaveYear, getLeaveYearStartDate(emp.getOrganisation().getId(), leaveYear));
    }

    // ========================
    // 2. LEAVE BALANCE MANAGEMENT
    // ========================

    @Override
    public void initializeNewLeaveTypeBalances(LeaveType leaveType, String leaveYear, Long orgId) {
        List<Employee> employees = employeeRepository.findByOrganisationIdAndDeletedFalse(orgId);

        for (Employee emp : employees) {
            balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(emp, leaveType, leaveYear)
                    .orElseGet(() -> {
                        EmployeeLeaveBalance bal = EmployeeLeaveBalance.builder()
                                .employee(emp)
                                .organisation(leaveType.getOrganisation())
                                .leaveType(leaveType)
                                .leaveYear(leaveYear)
                                .openingBalance(
                                        leaveType.getAnnualLimit() != null ? leaveType.getAnnualLimit().doubleValue()
                                                : 0.0)
                                .closingBalance(
                                        leaveType.getAnnualLimit() != null ? leaveType.getAnnualLimit().doubleValue()
                                                : 0.0)
                                .lastUpdatedOn(LocalDateTime.now())
                                .build();
                        return balanceRepository.save(bal);
                    });
        }
        ;
    }

    @Override
    public void accrueMonthlyLeaves(Long orgId, String leaveYear) {
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));
        List<EmployeeLeaveBalance> balances = balanceRepository.findAll();
        for (EmployeeLeaveBalance bal : balances) {
            if (bal.getOrganisation().equals(org)) {
                double rate = bal.getLeaveType().getAccrualRate() != null ? bal.getLeaveType().getAccrualRate() : 0;
                bal.setAccrued(bal.getAccrued() + rate);
                bal.setClosingBalance(bal.getClosingBalance() + rate);
                bal.setLastUpdatedOn(LocalDateTime.now());
                balanceRepository.save(bal);
            }
        }
    }

    // ========================
    // 3. CALCULATE LEAVE DAYS (Holidays, Half-Days)
    // ========================

    // @Override
    // public Double calculateLeaveDays(LocalDate startDate, LocalDate endDate, Long
    // orgId) {
    // long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
    // return (double) totalDays;
    // }

    private boolean isHalf(String s) {
        return s != null && (s.equalsIgnoreCase("FIRST_HALF") || s.equalsIgnoreCase("SECOND_HALF"));
    }

    @Override
    public double calculateLeaveDays(LeaveRequestDTO req, Long orgId, LeaveType leaveType) {
        long totalDays = ChronoUnit.DAYS.between(req.getStartDate(), req.getEndDate()) + 1;
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));
        List<Holiday> holidays = holidayRepository.findByOrganisationAndHolidayDateBetween(org, req.getStartDate(),
                req.getEndDate());
        if (!Boolean.TRUE.equals(leaveType.getIncludeHolidaysInLeave())) {
            totalDays -= holidays.size();
        }

        // half-day handling:
        if (req.getStartDate().equals(req.getEndDate())) {
            // single day
            if (isHalf(req.getStartDayBreakdown()) || isHalf(req.getEndDayBreakdown())) {
                if (isHalf(req.getStartDayBreakdown()) && isHalf(req.getEndDayBreakdown())
                        && !req.getStartDayBreakdown().equalsIgnoreCase(req.getEndDayBreakdown())) {
                    return 1.0; // opposite halves = full day
                }
                return 0.5;
            }
            return Math.max(totalDays, 1.0);
        } else {
            double adjustment = 0.0;
            if (isHalf(req.getStartDayBreakdown()))
                adjustment -= 0.5;
            if (isHalf(req.getEndDayBreakdown()))
                adjustment -= 0.5;
            return Math.max(totalDays + adjustment, 0.5);
        }
    }

    @Override
    public String getCurrentFinancialYear(Long orgId) {
        LocalDate start = getFYStartDate(orgId);
        LocalDate end = getFYEndDate(orgId);
        return String.format("FY%d-%02d", start.getYear(), end.getYear() % 100);
    }

    @Override
    public String getCurrentLeaveYear(Long orgId) {
        return formatLeaveYear(getLeaveYearStartDate(orgId));
    }

    @Override
    public Map<String, Object> getLeaveStatistics(Long orgId) {
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new OrganisationNotFoundException(orgId));
        List<Leave> leaves = leaveRepository.findByOrganisationId(orgId);
        Map<String, Long> stats = new HashMap<>();
        for (Leave.LeaveStatus status : Leave.LeaveStatus.values()) {
            stats.put(status.name(), leaves.stream().filter(l -> l.getLeaveStatus() == status).count());
        }
        return Map.of("totalLeaves", leaves.size(), "statusStats", stats);
    }

    @Override
    public Map<String, Object> getEmployeeLeaveStats(Long employeeId, String leaveYear) {
        List<LeaveResponseDTO> leaves = getEmployeeLeaves(employeeId, leaveYear);
        Map<String, Long> stats = new HashMap<>();
        for (Leave.LeaveStatus status : Leave.LeaveStatus.values()) {
            stats.put(status.name(), leaves.stream().filter(l -> l.getStatus().equals(status.name())).count());
        }
        return Map.of("totalLeaves", leaves.size(), "statusStats", stats);
    }

    // ====== Helper Methods ======
    @Override
    public void validateLeaveDates(LocalDate start, LocalDate end) {
        if (start.isAfter(end))
            throw new InvalidDateRangeException("Start date cannot be after end date.");
        if (start.isBefore(LocalDate.now(clock)))
            throw new InvalidDateRangeException("Cannot apply leave for past dates.");
    }

    // private void checkLeaveBalance(Employee emp, LeaveType type, double
    // requested, String ly) {
    // EmployeeLeaveBalance bal = balanceRepository
    // .findByEmployeeIdAndLeaveTypeIdAndLeaveYear(emp.getId(), type.getId(), ly)
    // .or(() ->
    // balanceRepository.findTopByEmployeeIdAndLeaveTypeIdOrderByIdDesc(emp.getId(),
    // type.getId()))
    // .orElseThrow(() -> new ResourceNotFoundException(
    // "Leave balance not found for emp=" + emp.getId() + ", type=" + type.getId() +
    // ", year=" + ly));
    // double remaining = bal.getClosingBalance() - bal.getAvailed();
    // if (requested > remaining)
    // throw new InsufficientLeaveBalanceException(requested,
    // bal.getClosingBalance());
    // }

    /**
     * Save-time assertions for a new leave. Extracted as a static method so the
     * guards are unit-testable without booting the service graph.
     */
    static void assertLeaveReadyToSave(Leave leave) {
        if (leave.getLeaveYear() == null || leave.getLeaveYear().isBlank()) {
            throw new IllegalStateException("leaveYear must be set");
        }
        if (leave.getAppliedOn() == null) {
            throw new IllegalStateException("appliedOn must be set");
        }
        if (leave.getStartDate() == null || leave.getEndDate() == null) {
            throw new IllegalStateException("startDate and endDate must be set");
        }
        if (leave.getStartDate().isAfter(leave.getEndDate())) {
            throw new IllegalStateException("startDate must not be after endDate");
        }
        // Past start dates are legitimate for admin/back-dated settlement paths;
        // only the employee-facing applyLeave validates "no past dates".
    }

    private void validateLeaveYearMatchesStartDate(Leave leave) {
        if (leave.getLeaveYear() == null || leave.getLeaveYear().isBlank()) {
            throw new IllegalStateException("leaveYear must be set");
        }
        String expected = getLeaveYearForDate(leave.getOrganisation().getId(), leave.getStartDate());
        if (!expected.equals(leave.getLeaveYear())) {
            throw new IllegalStateException("Leave " + leave.getId() + " has leaveYear " + leave.getLeaveYear()
                    + " but its start date " + leave.getStartDate() + " belongs to " + expected);
        }
    }

    private void requireNoApprovedOverlap(Leave leave) {
        if (leaveRepository.existsOverlappingApprovedLeave(
                leave.getEmployee().getId(),
                leave.getLeaveType().getId(),
                leave.getStartDate(),
                leave.getEndDate(),
                leave.getId())) {
            throw new OverlappingLeaveException();
        }
    }

    private void requireBalanceRow(Leave leave) {
        // Take the write lock here, before any balance read, so a concurrent
        // approval cannot leave this transaction holding a stale managed entity.
        balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYearForUpdate(
                leave.getEmployee(), leave.getLeaveType(), leave.getLeaveYear())
                .orElseThrow(() -> new ResourceNotFoundException("EmployeeLeaveBalance", "employeeCode",
                        leave.getEmployee().getEmployeeCode()));
    }

    private void assertBalanceMatchesApprovedLeaves(Leave leave) {
        balanceGuard.checkBalance(leave.getEmployee().getId(), leave.getLeaveType().getId(), leave.getLeaveYear())
                .ifPresent(violation -> {
                    throw new IllegalStateException(
                            "Leave balance invariant violated after balance mutation: " + violation.getMessage());
                });
    }

    private void updateBalanceOnApproval(Leave leave) {
        String ly = leave.getLeaveYear();
        EmployeeLeaveBalance bal = balanceRepository
                .findByEmployeeAndLeaveTypeAndLeaveYearForUpdate(leave.getEmployee(), leave.getLeaveType(), ly)
                .orElseThrow(() -> new ResourceNotFoundException("EmployeeLeaveBalance", "employeeCode",
                        leave.getEmployee().getEmployeeCode()));
        bal.setAvailed(bal.getAvailed() + leave.getLeaveDays());
        bal.setClosingBalance(bal.getClosingBalance() - leave.getLeaveDays());
        bal.setLastUpdatedOn(LocalDateTime.now(clock));
        balanceRepository.save(bal);
    }

    private LeaveResponseDTO toResponseDTO(Leave leave) {

        String approverName = Optional.ofNullable(leave.getApprovedBy())
                .map(approvedby -> approvedby.getEmployee() != null ? approvedby.getEmployee() : null)
                .map(emp -> emp.getFirstName() + " " + emp.getLastName())
                .orElseGet(() -> {
                    if (leave.getApprovedBy() != null) {
                        return leave.getApprovedBy().getSystemRole().toString();
                    }
                    return "";
                });

        return LeaveResponseDTO.builder()
                .id(leave.getId())
                .employeeId(leave.getEmployee().getId())
                .employeeName(leave.getEmployee().getFirstName() + " " + leave.getEmployee().getLastName())
                .leaveTypeId(leave.getLeaveType().getId())
                .leaveTypeName(leave.getLeaveType().getName())
                .startDate(leave.getStartDate())
                .startDayBreakdown(
                        leave.getStartDayBreakdown() != null ? leave.getStartDayBreakdown().toString() : null)
                .endDate(leave.getEndDate())
                .endDayBreakdown(leave.getEndDayBreakdown() != null ? leave.getEndDayBreakdown().toString() : null)
                .leaveDays(leave.getLeaveDays())
                .reason(leave.getReason())
                .status(leave.getLeaveStatus().toString())
                .appliedOn(leave.getAppliedOn())
                .approvedOn(leave.getApprovedOn() != null ? leave.getApprovedOn() : null)
                .approverById(leave.getApprovedBy() != null ? leave.getApprovedBy().getId() : null)
                .approverName(leave.getApprovedBy() != null ? approverName : null)
                .approverRemarks(leave.getApproverRemarks())
                .leaveYear(leave.getLeaveYear())
                .build();
    }

    private LeaveRequestDTO toRequestDTO(Leave leave) {
        LeaveRequestDTO dto = new LeaveRequestDTO();
        dto.setLeaveTypeId(leave.getLeaveType().getId());
        dto.setStartDate(leave.getStartDate());
        dto.setEndDate(leave.getEndDate());
        dto.setReason(leave.getReason());
        return dto;
    }

    public EmployeeLeaveBalanceDTO toDto(EmployeeLeaveBalance balance) {
        return EmployeeLeaveBalanceDTO.builder()
                .id(balance.getId())
                .employeeId(balance.getEmployee().getId())
                .employeeName(balance.getEmployee().getFirstName())
                .employeeCode(balance.getEmployee().getEmployeeCode()) // if exists
                .departmentName(balance.getEmployee().getDepartment().getName()) // if exists
                .leaveTypeId(balance.getLeaveType().getId())
                .leaveTypeName(balance.getLeaveType().getName())
                .isPaid(balance.getLeaveType().getIsPaid())
                .leaveYear(balance.getLeaveYear())
                .openingBalance(balance.getOpeningBalance())
                .accrued(balance.getAccrued())
                .availed(balance.getAvailed())
                .carriedForward(balance.getCarriedForward())
                .encashed(balance.getEncashed())
                .closingBalance(balance.getClosingBalance())
                .build();
    }

}
