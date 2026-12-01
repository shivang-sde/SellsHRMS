package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceLeaveSyncServiceImplTest {

    @Mock
    private AttendanceSummaryRepository attendanceSummaryRepository;

    @InjectMocks
    private AttendanceLeaveSyncServiceImpl attendanceLeaveSyncService;

    private Employee employee;
    private Organisation organisation;
    private LeaveType leaveType;

    @BeforeEach
    void setUp() {
        organisation = Organisation.builder()
                .id(1L)
                .name("Test Org")
                .build();

        employee = Employee.builder()
                .id(1L)
                .firstName("John")
                .lastName("Doe")
                .organisation(organisation)
                .build();

        leaveType = LeaveType.builder()
                .id(1L)
                .name("Casual Leave")
                .organisation(organisation)
                .build();
    }

    @Test
    void syncApprovedLeaveToAttendance_singleDayFullLeave_shouldUpdateStatusToOnLeave() {
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = leave(1L, leaveDate, leaveDate, 1.0);

        AttendanceSummary existingSummary = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(leaveDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .source(AttendanceSummary.AttendanceSource.AUTO_SYSTEM)
                .workHours(0.0)
                .remarks("Initially absent")
                .build();

        when(attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(1L, leaveDate, leaveDate))
                .thenReturn(List.of(existingSummary));

        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, existingSummary.getStatus());
        assertEquals(leave, existingSummary.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, existingSummary.getSource());
        assertEquals("Initially absent", existingSummary.getRemarks());
        verify(attendanceSummaryRepository).save(existingSummary);
    }

    @Test
    void syncApprovedLeaveToAttendance_singleDayHalfLeave_shouldUpdateStatusToHalfDay() {
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = leave(1L, leaveDate, leaveDate, 0.5);

        AttendanceSummary existingSummary = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(leaveDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .workHours(4.0)
                .remarks("Some remarks")
                .build();

        when(attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(1L, leaveDate, leaveDate))
                .thenReturn(List.of(existingSummary));

        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, existingSummary.getStatus());
        assertEquals(leave, existingSummary.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, existingSummary.getSource());
        assertEquals(4.0, existingSummary.getWorkHours());
        assertEquals("Some remarks", existingSummary.getRemarks());
    }

    @Test
    void syncApprovedLeaveToAttendance_multiDayLeave_linksEverySummary() {
        LocalDate startDate = LocalDate.of(2025, 1, 15);
        LocalDate endDate = LocalDate.of(2025, 1, 17);
        Leave leave = leave(1L, startDate, endDate, 2.5);

        AttendanceSummary first = summary(1L, startDate);
        AttendanceSummary middle = summary(2L, startDate.plusDays(1));
        AttendanceSummary last = summary(3L, endDate);

        when(attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(1L, startDate, endDate))
                .thenReturn(List.of(first, middle, last));

        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        // Status is derived from the leave's total days, not per-date breakdown.
        for (AttendanceSummary summary : List.of(first, middle, last)) {
            assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary.getStatus());
            assertEquals(leave, summary.getLeave());
            assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, summary.getSource());
        }
    }

    @Test
    void syncApprovedLeaveToAttendance_noSummaries_shouldBeNoOp() {
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = leave(1L, leaveDate, leaveDate, 1.0);

        when(attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(1L, leaveDate, leaveDate))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave));
        verify(attendanceSummaryRepository, never()).save(any());
    }

    @Test
    void syncApprovedLeaveToAttendance_summaryAlreadyLinkedToSameLeave_isSkipped() {
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = leave(1L, leaveDate, leaveDate, 1.0);

        AttendanceSummary existingSummary = summary(1L, leaveDate);
        existingSummary.setLeave(leave);
        existingSummary.setStatus(AttendanceSummary.AttendanceStatus.PRESENT);

        when(attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(1L, leaveDate, leaveDate))
                .thenReturn(List.of(existingSummary));

        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        assertEquals(AttendanceSummary.AttendanceStatus.PRESENT, existingSummary.getStatus());
        verify(attendanceSummaryRepository, never()).save(any());
    }

    @Test
    void syncApprovedLeaveToAttendance_summaryLinkedToDifferentLeave_throwsInsteadOfStealing() {
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave newLeave = leave(1L, leaveDate, leaveDate, 1.0);
        Leave otherLeave = leave(2L, leaveDate, leaveDate, 1.0);

        AttendanceSummary existingSummary = summary(1L, leaveDate);
        existingSummary.setLeave(otherLeave);
        existingSummary.setStatus(AttendanceSummary.AttendanceStatus.HALF_DAY);

        when(attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(1L, leaveDate, leaveDate))
                .thenReturn(List.of(existingSummary));

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> attendanceLeaveSyncService.syncApprovedLeaveToAttendance(newLeave));

        assertTrue(error.getMessage().contains("overlaps existing attendance regularization"));
        assertEquals(otherLeave, existingSummary.getLeave());
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, existingSummary.getStatus());
        verify(attendanceSummaryRepository, never()).save(any());
    }

    private Leave leave(Long id, LocalDate startDate, LocalDate endDate, double leaveDays) {
        return Leave.builder()
                .id(id)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(startDate)
                .endDate(endDate)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(leaveDays)
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();
    }

    private AttendanceSummary summary(Long id, LocalDate date) {
        return AttendanceSummary.builder()
                .id(id)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(date)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();
    }
}
