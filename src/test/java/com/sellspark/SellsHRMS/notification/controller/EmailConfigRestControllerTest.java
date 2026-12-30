package com.sellspark.SellsHRMS.notification.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.sellspark.SellsHRMS.notification.dto.EmailConfigDTO;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.service.EmailConfigService;
import com.sellspark.SellsHRMS.payload.ApiResponse;

@ExtendWith(MockitoExtension.class)
class EmailConfigRestControllerTest {

    @Mock
    private EmailConfigService emailConfigService;

    @InjectMocks
    private EmailConfigRestController controller;

    private EmailConfigDTO dto() {
        return EmailConfigDTO.builder()
                .orgId(1L)
                .smtpHost("smtp.example.com")
                .smtpPort(587)
                .smtpUsername("user@example.com")
                .smtpPassword("secret")
                .useTls(true)
                .useSsl(false)
                .fromEmail("from@example.com")
                .fromName("Org")
                .build();
    }

    @Test
    void testEndpointReturnsSuccessWhenServiceSucceeds() {
        when(emailConfigService.testSmtpConnection(ArgumentMatchers.any())).thenReturn(true);

        ResponseEntity<ApiResponse<Boolean>> response = controller.testEmailConfig(dto());

        assertEquals(true, response.getBody().isSuccess());
        assertEquals(Boolean.TRUE, response.getBody().getData());
    }

    @Test
    void testEndpointReturnsFailureWhenServiceReturnsFalse() {
        when(emailConfigService.testSmtpConnection(ArgumentMatchers.any())).thenReturn(false);

        ResponseEntity<ApiResponse<Boolean>> response = controller.testEmailConfig(dto());

        assertEquals(false, response.getBody().isSuccess());
    }

    @Test
    void testEndpointPropagatesInvalidSmtpException() {
        when(emailConfigService.testSmtpConnection(ArgumentMatchers.any()))
                .thenThrow(new InvalidSMTPConfigException("bad smtp"));

        assertThrows(InvalidSMTPConfigException.class, () -> controller.testEmailConfig(dto()));
    }
}