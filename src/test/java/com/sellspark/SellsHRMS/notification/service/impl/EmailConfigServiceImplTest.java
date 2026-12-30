package com.sellspark.SellsHRMS.notification.service.impl;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.notification.dto.EmailConfigDTO;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.notification.service.EmailConfigService;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.notification.mapper.OrgEmailConfigMapper;

@ExtendWith(MockitoExtension.class)
class EmailConfigServiceImplTest {

    @Mock
    private OrganisationEmailConfigRepository configRepo;
    @Mock
    private OrganisationRepository orgRepo;
    @Mock
    private OrgEmailConfigMapper emailConfigMapper;

    private EmailConfigService service;

    @BeforeEach
    void setUp() {
        service = new EmailConfigServiceImpl(configRepo, orgRepo, emailConfigMapper);
    }

    @Test
    void testThrowsWhenDtoNull() {
        assertThrows(InvalidSMTPConfigException.class, () -> service.testSmtpConnection(null));
    }

    @Test
    void testThrowsWhenHostMissing() {
        EmailConfigDTO dto = base();
        dto.setSmtpHost("");
        assertThrows(InvalidSMTPConfigException.class, () -> service.testSmtpConnection(dto));
    }

    @Test
    void testThrowsWhenPortMissing() {
        EmailConfigDTO dto = base();
        dto.setSmtpPort(null);
        assertThrows(InvalidSMTPConfigException.class, () -> service.testSmtpConnection(dto));
    }

    @Test
    void testThrowsWhenUsernameMissing() {
        EmailConfigDTO dto = base();
        dto.setSmtpUsername("");
        assertThrows(InvalidSMTPConfigException.class, () -> service.testSmtpConnection(dto));
    }

    @Test
    void testThrowsWhenPasswordMissing() {
        EmailConfigDTO dto = base();
        dto.setSmtpPassword("");
        assertThrows(InvalidSMTPConfigException.class, () -> service.testSmtpConnection(dto));
    }

    @Test
    void testThrowsWhenFromEmailMissing() {
        EmailConfigDTO dto = base();
        dto.setFromEmail("");
        assertThrows(InvalidSMTPConfigException.class, () -> service.testSmtpConnection(dto));
    }

    private EmailConfigDTO base() {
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
}