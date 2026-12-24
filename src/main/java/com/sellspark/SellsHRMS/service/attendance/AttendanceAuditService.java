package com.sellspark.SellsHRMS.service.attendance;

import java.util.List;

import com.sellspark.SellsHRMS.dto.attendance.AttendanceAuditResponse;

public interface AttendanceAuditService {
    List<AttendanceAuditResponse> getAuditBySummaryId(Long summaryId, Long employeeId, Long organisationId, String systemRole);
}
