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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
        // Given
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = Leave.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(leaveDate)
                .endDate(leaveDate)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(1.0)
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();

        AttendanceSummary existingSummary = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(leaveDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .source(AttendanceSummary.AttendanceSource.AUTO_SYSTEM)
                .punchRecord(null)
                .effectivePunchIn(null)
                .effectivePunchOut(null)
                .workHours(0.0)
                .overtimeHours(0.0)
                .isLate(false)
                .isEarlyOut(false)
                .remarks("Initially absent")
                .build();

        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(anyLong(), any(LocalDate.class)))
                .thenReturn(Optional.of(existingSummary));

        // When
        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        // Then
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, existingSummary.getStatus());
        assertEquals(leave, existingSummary.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, existingSummary.getSource());
        // Ensure punch-related fields are NOT cleared
        assertNull(existingSummary.getPunchRecord());
        assertNull(existingSummary.getEffectivePunchIn());
        assertNull(existingSummary.getEffectivePunchOut());
        assertEquals(0.0, existingSummary.getWorkHours());
        assertEquals("Initially absent", existingSummary.getRemarks());
    }

    @Test
    void syncApprovedLeaveToAttendance_singleDayHalfLeave_shouldUpdateStatusToHalfDay() {
        // Given
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = Leave.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(leaveDate)
                .endDate(leaveDate)
                .startDayBreakdown(Leave.DayBreakdown.FIRST_HALF)
                .endDayBreakdown(Leave.DayBreakdown.FIRST_HALF)
                .leaveDays(0.5)
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();

        AttendanceSummary existingSummary = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(leaveDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .source(AttendanceSummary.AttendanceSource.AUTO_SYSTEM)
                .workHours(4.0)
                .remarks("Some remarks")
                .build();

        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(anyLong(), any(LocalDate.class)))
                .thenReturn(Optional.of(existingSummary));

        // When
        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        // Then
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, existingSummary.getStatus());
        assertEquals(leave, existingSummary.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, existingSummary.getSource());
        // Ensure existing data is preserved
        assertEquals(4.0, existingSummary.getWorkHours());
        assertEquals("Some remarks", existingSummary.getRemarks());
    }

    @Test
    void syncApprovedLeaveToAttendance_multiDayLeave_shouldUpdateAllDatesCorrectly() {
        // Given
        LocalDate startDate = LocalDate.of(2025, 1, 15);
        LocalDate endDate = LocalDate.of(2025, 1, 17);
        
        Leave leave = Leave.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(startDate)
                .endDate(endDate)
                .startDayBreakdown(Leave.DayBreakdown.FIRST_HALF)  // First day is half day
                .endDayBreakdown(Leave.DayBreakdown.SECOND_HALF)   // Last day is half day
                .leaveDays(2.5)  // 0.5 + 1.0 + 0.5
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();

        AttendanceSummary summary15 = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(startDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        AttendanceSummary summary16 = AttendanceSummary.builder()
                .id(2L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(startDate.plusDays(1))
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        AttendanceSummary summary17 = AttendanceSummary.builder()
                .id(3L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(endDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(startDate)))
                .thenReturn(Optional.of(summary15));
        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(startDate.plusDays(1))))
                .thenReturn(Optional.of(summary16));
        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(endDate)))
                .thenReturn(Optional.of(summary17));

        // When
        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        // Then
        // First day should be HALF_DAY
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, summary15.getStatus());
        assertEquals(leave, summary15.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, summary15.getSource());

        // Middle day should be ON_LEAVE (full day)
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary16.getStatus());
        assertEquals(leave, summary16.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, summary16.getSource());

        // Last day should be HALF_DAY
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, summary17.getStatus());
        assertEquals(leave, summary17.getLeave());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, summary17.getSource());
    }

    @Test
    void syncApprovedLeaveToAttendance_multiDayLeave_fullDaysOnly_shouldUpdateAllToOnLeave() {
        // Given
        LocalDate startDate = LocalDate.of(2025, 1, 15);
        LocalDate endDate = LocalDate.of(2025, 1, 17);
        
        Leave leave = Leave.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(startDate)
                .endDate(endDate)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(3.0)  // 3 full days
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();

        AttendanceSummary summary15 = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(startDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        AttendanceSummary summary16 = AttendanceSummary.builder()
                .id(2L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(startDate.plusDays(1))
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        AttendanceSummary summary17 = AttendanceSummary.builder()
                .id(3L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(endDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(startDate)))
                .thenReturn(Optional.of(summary15));
        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(startDate.plusDays(1))))
                .thenReturn(Optional.of(summary16));
        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(endDate)))
                .thenReturn(Optional.of(summary17));

        // When
        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        // Then - all days should be ON_LEAVE
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary15.getStatus());
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary16.getStatus());
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary17.getStatus());
    }

    @Test
    void syncApprovedLeaveToAttendance_missingSummary_shouldSkipDate() {
        // Given
        LocalDate leaveDate = LocalDate.of(2025, 1, 15);
        Leave leave = Leave.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(leaveDate)
                .endDate(leaveDate)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(1.0)
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();

        // No attendance summary exists for this date
        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(anyLong(), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        // When - should not throw, just skip
        assertDoesNotThrow(() -> 
            attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave));

        // Then - verify that the repository was called
        verify(attendanceSummaryRepository, times(1))
                .findByEmployeeIdAndAttendanceDate(eq(1L), eq(leaveDate));
    }

    @Test
    void syncApprovedLeaveToAttendance_firstDaySecondHalf_shouldBeHalfDay() {
        // Given
        LocalDate startDate = LocalDate.of(2025, 1, 15);
        LocalDate endDate = LocalDate.of(2025, 1, 16);
        
        Leave leave = Leave.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .leaveType(leaveType)
                .startDate(startDate)
                .endDate(endDate)
                .startDayBreakdown(Leave.DayBreakdown.SECOND_HALF)  // First day is second half
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(1.5)
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .build();

        AttendanceSummary summary15 = AttendanceSummary.builder()
                .id(1L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(startDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        AttendanceSummary summary16 = AttendanceSummary.builder()
                .id(2L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(endDate)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(startDate)))
                .thenReturn(Optional.of(summary15));
        when(attendanceSummaryRepository.findByEmployeeIdAndAttendanceDate(eq(1L), eq(endDate)))
                .thenReturn(Optional.of(summary16));

        // When
        attendanceLeaveSyncService.syncApprovedLeaveToAttendance(leave);

        // Then
        // First day (second half) should be HALF_DAY
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, summary15.getStatus());
        // Second day (full day) should be ON_LEAVE
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary16.getStatus());
    }
}