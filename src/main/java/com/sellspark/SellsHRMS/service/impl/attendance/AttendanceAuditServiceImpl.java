package com.sellspark.SellsHRMS.service.impl.attendance;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.attendance.AttendanceAuditResponse;
import com.sellspark.SellsHRMS.entity.AttendanceAudit;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Employee;
import org.springframework.security.access.AccessDeniedException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.repository.AttendanceAuditRepository;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.service.attendance.AttendanceAuditService;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;

@Service
public class AttendanceAuditServiceImpl implements AttendanceAuditService {

    @Autowired
    private AttendanceAuditRepository auditRepo;

    @Autowired
    private AttendanceSummaryRepository summaryRepo;

    @Autowired
    private EmployeeRepository employeeRepo;

    @Autowired
    private EmployeeHierarchyUtil employeeHierarchyUtil;

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceAuditResponse> getAuditBySummaryId(Long summaryId, Long employeeId, Long organisationId, String systemRole) {
        AttendanceSummary summary = summaryRepo.findById(summaryId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance summary not found"));

        Long summaryOrgId = summary.getOrganisation().getId();
        Long targetEmployeeId = summary.getEmployee().getId();

        boolean superAdmin = "SUPER_ADMIN".equals(systemRole);
        boolean orgAdmin = "ORG_ADMIN".equals(systemRole);

        // Organisation scope enforcement
        if (!superAdmin && !summaryOrgId.equals(organisationId)) {
            throw new ResourceNotFoundException("Attendance summary not found");
        }

        // Permission check
        boolean allowed = false;
        if (superAdmin) {
            allowed = true;
        } else if (orgAdmin) {
            allowed = true;
        } else if (employeeId != null) {
            // manager check: target must be a subordinate
            try {
                Set<Long> subs = employeeHierarchyUtil.getAllSubordinateIds(employeeId);
                if (subs != null && subs.contains(targetEmployeeId)) {
                    allowed = true;
                }
            } catch (Exception e) {
                // fall through
            }
        }

        if (!allowed) {
            throw new AccessDeniedException("You are not authorized to view this attendance audit");
        }

        List<AttendanceAudit> audits = auditRepo.findBySummaryIdOrderByEditedAtDesc(summaryId);

        ZoneId zone = ZoneId.of(summary.getOrganisation().getTimeZone());
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        List<AttendanceAuditResponse> response = new ArrayList<>();
        for (AttendanceAudit audit : audits) {
            AttendanceAuditResponse dto = new AttendanceAuditResponse();
            dto.setId(audit.getId());
            dto.setSummaryId(audit.getSummaryId());
            dto.setEmployeeId(audit.getEmployeeId());

            Long editorId = audit.getEditorId();
            if (editorId != null) {
                Optional<Employee> editorOpt = employeeRepo.findById(editorId);
                dto.setEditorName(editorOpt.map(Employee::getFullName).orElse("Unknown"));
            } else {
                dto.setEditorName("System");
            }
            dto.setEditorRole(audit.getEditorRole());

            dto.setAttendanceDate(audit.getAttendanceDate() != null ? audit.getAttendanceDate().toString() : null);

            if (audit.getOldPunchIn() != null) {
                dto.setOldPunchIn(audit.getOldPunchIn().atZone(zone).toOffsetDateTime());
            }
            if (audit.getOldPunchOut() != null) {
                dto.setOldPunchOut(audit.getOldPunchOut().atZone(zone).toOffsetDateTime());
            }
            if (audit.getNewPunchIn() != null) {
                dto.setNewPunchIn(audit.getNewPunchIn().atZone(zone).toOffsetDateTime());
            }
            if (audit.getNewPunchOut() != null) {
                dto.setNewPunchOut(audit.getNewPunchOut().atZone(zone).toOffsetDateTime());
            }

            dto.setOldStatus(audit.getOldStatus());
            dto.setNewStatus(audit.getNewStatus());
            dto.setReason(audit.getReason());

            if (audit.getEditedAt() != null) {
                dto.setEditedAt(audit.getEditedAt().format(fmt));
            }

            response.add(dto);
        }

        return response;
    }
}
