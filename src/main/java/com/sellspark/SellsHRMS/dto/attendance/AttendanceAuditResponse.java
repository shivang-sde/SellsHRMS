package com.sellspark.SellsHRMS.dto.attendance;

import java.time.OffsetDateTime;

import lombok.Data;

@Data
public class AttendanceAuditResponse {
    private Long id;
    private Long summaryId;
    private Long employeeId;
    private String editorName;
    private String editorRole;
    private String attendanceDate;
    private OffsetDateTime oldPunchIn;
    private OffsetDateTime oldPunchOut;
    private String oldStatus;
    private OffsetDateTime newPunchIn;
    private OffsetDateTime newPunchOut;
    private String newStatus;
    private String reason;
    private String editedAt;
}
