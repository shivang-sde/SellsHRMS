package com.sellspark.SellsHRMS.scheduler;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.sellspark.SellsHRMS.dto.leave.reconciliation.InvariantViolation;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.ReconciliationReport;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationAdmin;
import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.enums.TargetRole;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveReconciliationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Nightly tripwire. Logs and alerts only; it never heals. Auto-healing would
 * hide the bugs that reconciliation exists to expose.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LeaveReconciliationScheduler {

    private static final Logger ALERT = LoggerFactory.getLogger("LEAVE_RECONCILIATION_ALERT");

    private final OrganisationRepository organisationRepository;
    private final OrganisationAdminRepository organisationAdminRepository;
    private final LeaveReconciliationService reconciliationService;
    private final MailSenderFactory mailSenderFactory;

    @Scheduled(cron = "0 30 2 * * ?", zone = "Asia/Kolkata")
    public void runNightlyReconciliation() {
        log.info("Nightly leave reconciliation started");
        for (Organisation org : organisationRepository.findByIsActiveTrue()) {
            try {
                List<ReconciliationReport> reports = reconciliationService.reconcileAll(org.getId());
                List<InvariantViolation> violations = new ArrayList<>();
                for (ReconciliationReport report : reports) {
                    violations.addAll(report.getViolations());
                }

                if (violations.isEmpty()) {
                    log.debug("Leave reconciliation healthy for organisation {}", org.getId());
                    continue;
                }

                for (InvariantViolation violation : violations) {
                    ALERT.warn("org={} leaveYear={} type={} employeeId={} entity={}#{} expected={} actual={} message={}",
                            org.getId(), findYear(reports, violation), violation.getType(),
                            violation.getEmployeeId(), violation.getEntityType(), violation.getEntityId(),
                            violation.getExpected(), violation.getActual(), violation.getMessage());
                }
                alertOrgAdmin(org, violations);
            } catch (Exception e) {
                log.error("Leave reconciliation failed for organisation {}", org.getId(), e);
                ALERT.error("org={} reconciliation failed", org.getId(), e);
            }
        }
        log.info("Nightly leave reconciliation finished");
    }

    /**
     * Violations from a report do not carry the year themselves, so resolve it
     * from the report that contains the same entity.
     */
    private String findYear(List<ReconciliationReport> reports, InvariantViolation violation) {
        for (ReconciliationReport report : reports) {
            if (report.getViolations().contains(violation)) {
                return report.getLeaveYear();
            }
        }
        return "?";
    }

    private void alertOrgAdmin(Organisation org, List<InvariantViolation> violations) {
        List<OrganisationAdmin> admins = organisationAdminRepository.findByOrganisation(org).stream()
                .filter(admin -> admin.getEmail() != null && !admin.getEmail().isBlank())
                .toList();
        if (admins.isEmpty()) {
            log.warn("Leave reconciliation violations for organisation {} but no admin email is configured",
                    org.getId());
            return;
        }

        StringBuilder rows = new StringBuilder();
        for (InvariantViolation violation : violations) {
            rows.append("<tr>")
                    .append("<td>").append(escape(violation.getType())).append("</td>")
                    .append("<td>").append(escape(violation.getEntityType())).append(" #")
                    .append(violation.getEntityId()).append("</td>")
                    .append("<td>").append(escape(violation.getMessage())).append("</td>")
                    .append("</tr>");
        }
        String body = "<p>The nightly leave reconciliation found <strong>" + violations.size()
                + "</strong> invariant violation(s) for <strong>" + escape(org.getName()) + "</strong> on "
                + LocalDateTime.now() + ".</p>"
                + "<table border='1' cellpadding='6' cellspacing='0'>"
                + "<thead><tr><th>Invariant</th><th>Entity</th><th>Detail</th></tr></thead>"
                + "<tbody>" + rows + "</tbody></table>"
                + "<p>No data was changed automatically. Review the admin reconciliation endpoint and run heal "
                + "only after understanding the cause.</p>";

        try {
            for (OrganisationAdmin admin : admins) {
                mailSenderFactory.sendEmail(EmailRequestDTO.builder()
                        .orgId(org.getId())
                        .eventCode("LEAVE_RECONCILIATION_ALERT")
                        .targetRole(TargetRole.ADMIN)
                        .toEmail(admin.getEmail())
                        .toName(admin.getFullName() != null ? admin.getFullName() : "Admin")
                        .subject("Leave reconciliation alert - " + violations.size() + " violation(s)")
                        .body(body)
                        .emailType(EmailType.SYSTEM)
                        .build());
            }
        } catch (Exception e) {
            log.error("Failed to send leave reconciliation alert for organisation {}", org.getId(), e);
        }
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
