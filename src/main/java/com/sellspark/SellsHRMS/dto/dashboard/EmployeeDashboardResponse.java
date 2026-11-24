package com.sellspark.SellsHRMS.dto.dashboard;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dashboard-safe response. Deliberately excludes employee contact data,
 * documents, bank details, organisation identifiers and account/audit timestamps.
 */
public record EmployeeDashboardResponse(
        Section<Person> birthdays,
        Section<Person> anniversaries,
        Section<Holiday> holidays,
        Section<Event> events,
        Section<Announcement> announcements,
        Section<Reminder> reminders,
        Section<AttendanceMonth> attendanceMonth,
        Section<LeaveBalance> leaveBalances,
        Section<LeaveApplication> pendingLeaves,
        Section<Payslip> latestPayslip,
        Section<TaskItem> tasks) {

    public record Section<T>(String status, String message, List<T> items) {

        public static <T> Section<T> of(List<T> items, String emptyMessage) {
            if (items == null || items.isEmpty()) {
                return empty(emptyMessage);
            }
            return new Section<>("ok", null, List.copyOf(items));
        }

        public static <T> Section<T> empty(String message) {
            return new Section<>("empty", message, List.of());
        }

        public static <T> Section<T> error(String message) {
            return new Section<>("error", message, List.of());
        }
    }

    public record Person(String name, String dateLabel) {
    }

    public record Holiday(String name, String dateLabel) {
    }

    public record Event(String title, String dateLabel) {
    }

    public record Announcement(String title, String message) {
    }

    public record Reminder(String title, String description, LocalDateTime reminderAt) {
    }

    public record AttendanceMonth(
            String monthLabel,
            int present,
            int halfDay,
            int shortDay,
            int absent,
            int leave,
            int holiday,
            int weekOff,
            int lateCount,
            int earlyOutCount,
            double totalHours) {
    }

    public record LeaveBalance(String leaveType, Double available) {
    }

    public record LeaveApplication(
            String leaveType,
            LocalDate startDate,
            LocalDate endDate,
            Double days,
            String status) {
    }

    public record Payslip(Long id, String period, Double netPay, String status, Boolean credited) {
    }

    public record TaskItem(String title, String status, LocalDateTime reminderAt) {
    }
}
