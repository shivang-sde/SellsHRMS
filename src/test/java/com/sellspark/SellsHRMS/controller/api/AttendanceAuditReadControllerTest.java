package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceAuditResponse;
import com.sellspark.SellsHRMS.service.attendance.AttendanceAuditService;

@ExtendWith(MockitoExtension.class)
class AttendanceAuditReadControllerTest {

    @Mock
    private AttendanceAuditService attendanceAuditService;

    @InjectMocks
    private AttendanceAuditReadController controller;

    @Test
    void returnsAuditHistoryForSummary() {
        UserPrincipal principal = principal("ORG_ADMIN", 1L, 10L);
        AttendanceAuditResponse item = new AttendanceAuditResponse();
        item.setId(1L);
        when(attendanceAuditService.getAuditBySummaryId(5L, 10L, 1L, "ORG_ADMIN"))
                .thenReturn(List.of(item));

        ResponseEntity<List<AttendanceAuditResponse>> response = controller.getAuditHistoryBySummaryId(5L, principal);

        assertEquals(200, response.getStatusCode().value());
        assertSame(item, response.getBody().get(0));
        verify(attendanceAuditService).getAuditBySummaryId(5L, 10L, 1L, "ORG_ADMIN");
    }

    @Test
    void deniesUnauthenticated() {
        assertThrows(AccessDeniedException.class, () -> controller.getAuditHistoryBySummaryId(5L, null));
        verifyNoInteractions(attendanceAuditService);
    }

    private UserPrincipal principal(String role, Long organisationId, Long employeeId) {
        return UserPrincipal.builder()
                .systemRole(role)
                .organisationId(organisationId)
                .employeeId(employeeId)
                .build();
    }
}
