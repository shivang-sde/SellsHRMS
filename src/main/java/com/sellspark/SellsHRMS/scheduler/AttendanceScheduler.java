package com.sellspark.SellsHRMS.scheduler;

import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class AttendanceScheduler {

    private static final Long ROOT_ORG_ID = 1L;
    private static final String DEFAULT_ZONE = "Asia/Kolkata";
    private static final LocalTime DEFAULT_CLOSED = LocalTime.of(19, 0);
    private static final int DEFAULT_EARLY_GRACE = 10;

    private final OrganisationRepository organisationRepo;
    private final OrganisationPolicyRepository policyRepo;
    private final EmployeeRepository employeeRepo;
    private final AttendanceSummaryRepository summaryRepo;
    private final HolidayRepository holidayRepo;
    private final LeaveRepository leaveRepo;
    private final PunchInOutRepository punchRepo;

    // ================= PRE-MARK =================

    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void preMarkDailyAttendance() {

        log.info("========== PRE-MARK START ==========");

        List<Organisation> orgs = activeOrgs();

        log.info("Eligible active orgs found: {}", orgs.size());

        for (Organisation org : orgs) {
            try {
                ZoneId zoneId = zoneOf(org);
                LocalDate today = LocalDate.now(zoneId);

                log.info("Processing org {} - {} for {}", org.getId(), org.getName(), today);

                OrganisationPolicy policy = policyRepo
                        .findByOrganisationId(org.getId())
                        .orElse(null);

                if (policy == null) {
                    log.warn("Policy missing for org {}", org.getId());
                    continue;
                }

                List<Employee> employees = employeeRepo
                        .findByOrganisationIdAndDeletedFalse(org.getId())
                        .stream()
                        .filter(emp -> emp.getStatus() == Employee.EmployeeStatus.ACTIVE)
                        .toList();

                log.info("Org {} active employees: {}", org.getId(), employees.size());

                int created = 0;
                int skipped = 0;
                int failed = 0;

                for (Employee emp : employees) {
                    try {
                        if (summaryRepo.findByEmployeeIdAndAttendanceDate(emp.getId(), today).isPresent()) {
                            skipped++;
                            continue;
                        }

                        boolean isHoliday = holidayRepo
                                .existsByOrganisationIdAndHolidayDate(org.getId(), today);

                        boolean isWeekOff = isWeekOff(today, policy);

                        boolean isLeave = leaveRepo
                                .existsByEmployeeAndDateAndApproved(emp.getId(), today);

                        Optional<Leave> leave = leaveRepo.findApprovedLeaveByEmployeeAndDate(emp.getId(), today);

                        AttendanceSummary.AttendanceStatus status;
                        String remarks;

                        if (isHoliday) {
                            status = AttendanceSummary.AttendanceStatus.HOLIDAY;
                            remarks = "Holiday";
                        } else if (isWeekOff) {
                            status = AttendanceSummary.AttendanceStatus.WEEK_OFF;
                            remarks = "Week Off (Policy)";
                        } else if (isLeave) {
                            status = AttendanceSummary.AttendanceStatus.ON_LEAVE;
                            remarks = "On Leave";
                        } else {
                            status = AttendanceSummary.AttendanceStatus.ABSENT;
                            remarks = "Awaiting punch (Policy)";
                        }

                        summaryRepo.save(
                                AttendanceSummary.builder()
                                        .organisation(org)
                                        .employee(emp)
                                        .attendanceDate(today)
                                        .status(status)
                                        .leave(leave.orElse(null))
                                        .source(AttendanceSummary.AttendanceSource.AUTO_SYSTEM)
                                        .remarks(remarks)
                                        .build());

                        created++;

                    } catch (Exception e) {
                        failed++;
                        log.error("Pre-mark failed org {} emp {} : {}",
                                org.getId(), emp.getId(), e.getMessage(), e);
                    }
                }

                log.info("Org {} completed -> created={}, skipped={}, failed={}",
                        org.getId(), created, skipped, failed);

            } catch (Exception e) {
                log.error("Org level failure {} : {}", org.getId(), e.getMessage(), e);
            }
        }

        log.info("========== PRE-MARK END ==========");
    }

    // ================= RECONCILE =================

    @Scheduled(cron = "0 50 23 * * ?")
    @Transactional
    public void reconcileDailyAttendance() {

        log.info("========== RECONCILE START ==========");

        List<Organisation> orgs = activeOrgs();

        int processed = 0;
        int skipped = 0;
        int failed = 0;

        for (Organisation org : orgs) {
            ZoneId zoneId = zoneOf(org);
            LocalDate today = LocalDate.now(zoneId);

            List<AttendanceSummary> summaries = summaryRepo
                    .findByOrganisationIdAndAttendanceDateOrderByAttendanceDateDesc(org.getId(), today);

            // Also select records with null attendanceDate that have punchIn today,
            // so they are not missed by the auto punch-out process.
            try {
                List<AttendanceSummary> nullDateSummaries = summaryRepo
                        .findNullAttendanceDateByOrgAndPunchInDate(org.getId(), today);
                for (AttendanceSummary nds : nullDateSummaries) {
                    if (!summaries.contains(nds)) {
                        summaries.add(nds);
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to query null-attendance-date summaries for org {}: {}", org.getId(), e.getMessage());
            }

            for (AttendanceSummary summary : summaries) {
                try {
                    OrganisationPolicy policy = policyRepo
                            .findByOrganisationId(org.getId())
                            .orElse(null);

                    if (policy == null) {
                        skipped++;
                        log.warn("Skipping org {} due to missing policy", org.getId());
                        continue;
                    }

                    // single source of truth for auto punch-out time
                    LocalTime autoOutBase = Optional.ofNullable(policy.getAutoPunchOutTime())
                            .orElseGet(() -> Optional.ofNullable(policy.getOfficeClosed())
                                    .map(t -> t.plusMinutes(
                                            value(policy.getEarlyOutGraceMinutes(), DEFAULT_EARLY_GRACE)))
                                    .orElse(DEFAULT_CLOSED));
                    LocalTime finalAutoTime = autoOutBase
                            .plusMinutes(Optional.ofNullable(policy.getLateGraceMinutes()).orElse(0));

                    if (summary.getStatus() == AttendanceSummary.AttendanceStatus.HOLIDAY
                            || summary.getStatus() == AttendanceSummary.AttendanceStatus.WEEK_OFF
                            || summary.getStatus() == AttendanceSummary.AttendanceStatus.HOLIDAY_WORKED
                            || summary.getStatus() == AttendanceSummary.AttendanceStatus.WEEK_OFF_WORKED
                            || summary.getStatus() == AttendanceSummary.AttendanceStatus.ON_LEAVE) {
                        skipped++;
                        continue;
                    }

                    if (summary.getPunchRecord() == null) {
                        summary.setRemarks("Absent - No punch");
                        summaryRepo.save(summary);
                        processed++;
                        continue;
                    }

                    if (summary.getEffectivePunchOut() != null) {
                        skipped++;
                        continue;
                    }

                    PunchInOut punch = summary.getPunchRecord();

                    // Derive attendanceDate from punchIn if null (legacy or edge-case records).
                    if (summary.getAttendanceDate() == null && punch != null && punch.getPunchIn() != null) {
                        summary.setAttendanceDate(LocalDate.ofInstant(punch.getPunchIn(), zoneId));
                        log.info("Derived attendanceDate {} for summary {} from punchIn", summary.getAttendanceDate(), summary.getId());
                    }

                    if (summary.getAttendanceDate() == null) {
                        log.warn("Skipping summary {} due to null attendanceDate with no punchIn", summary.getId());
                        skipped++;
                        continue;
                    }

                    Instant autoPunchOut = LocalDateTime.of(summary.getAttendanceDate(), finalAutoTime)
                            .atZone(zoneId)
                            .toInstant();

                    if (!autoPunchOut.isAfter(punch.getPunchIn())) {
                        autoPunchOut = autoPunchOut.plus(Duration.ofDays(1));
                    }

                    Duration duration = Duration.between(punch.getPunchIn(), autoPunchOut);

                    double hours = Math.max(0, duration.toMinutes() / 60.0);
                    hours = Math.round(hours * 100.0) / 100.0;

                    double fullDay = Optional.ofNullable(policy.getStandardDailyHours()).orElse(8.0);
                    double halfDay = fullDay / 2;

                    if (hours >= fullDay) {
                        summary.setStatus(AttendanceSummary.AttendanceStatus.PRESENT);
                    } else if (hours >= halfDay) {
                        summary.setStatus(AttendanceSummary.AttendanceStatus.HALF_DAY);
                    } else {
                        summary.setStatus(AttendanceSummary.AttendanceStatus.SHORT_DAY);
                    }

                    if (punch.getAttendanceDate() == null) {
                        punch.setAttendanceDate(summary.getAttendanceDate());
                    }

                    punch.setPunchOut(autoPunchOut);
                    punch.setWorkHours(hours);
                    punchRepo.save(punch);

                    summary.setEffectivePunchOut(autoPunchOut);
                    summary.setWorkHours(hours);
                    summary.setRemarks("Auto punched out (Policy: " + finalAutoTime + ")");
                    summaryRepo.save(summary);

                    processed++;

                } catch (Exception e) {
                    failed++;
                    log.error("Reconcile failed summary {} : {}", summary.getId(), e.getMessage(), e);
                }
            }
        }

        log.info("Reconcile completed -> processed={}, skipped={}, failed={}",
                processed, skipped, failed);
        log.info("========== RECONCILE END ==========");
    }

    // ================= STALE OPEN PUNCH SWEEP =================

    @Scheduled(cron = "0 55 23 * * ?")
    @Transactional
    public void closeStaleOpenPunches() {
        log.info("========== STALE PUNCH SWEEP START ==========");
        int total = 0;
        for (Organisation org : activeOrgs()) {
            ZoneId zone = zoneOf(org);
            LocalDate today = LocalDate.now(zone);
            try {
                List<PunchInOut> stale = punchRepo.findOpenPunchesBefore(org.getId(), today);
                for (PunchInOut p : stale) {
                    if (p.getAttendanceDate() == null) {
                        p.setAttendanceDate(LocalDate.ofInstant(p.getPunchIn(), zone));
                    }
                    p.setPunchOut(p.getPunchIn());
                    p.setWorkHours(0.0);
                    p.setIsAutoPunchGenerated(true);
                    punchRepo.save(p);
                    total++;
                }
                if (!stale.isEmpty()) {
                    log.info("Org {} -> closed {} stale open punches", org.getId(), stale.size());
                }
            } catch (Exception e) {
                log.error("Stale sweep failed for org {} : {}", org.getId(), e.getMessage(), e);
            }
        }
        log.info("========== STALE PUNCH SWEEP END (closed={}) ==========", total);
    }

    // ================= HELPERS =================

    private List<Organisation> activeOrgs() {
        return organisationRepo.findAll()
                .stream()
                .filter(org -> Boolean.TRUE.equals(org.getIsActive()))
                .filter(org -> !ROOT_ORG_ID.equals(org.getId()))
                .toList();
    }

    private ZoneId zoneOf(Organisation org) {
        String zone = org.getTimeZone();
        return ZoneId.of(zone == null || zone.isBlank() ? DEFAULT_ZONE : zone);
    }

    private int value(Integer v, int fallback) {
        return v == null ? fallback : v;
    }

    private boolean isWeekOff(LocalDate date, OrganisationPolicy policy) {
        if (policy.getWeekOffDays() == null || policy.getWeekOffDays().isEmpty()) {
            return false;
        }
        return policy.getWeekOffDays().contains(date.getDayOfWeek());
    }
}