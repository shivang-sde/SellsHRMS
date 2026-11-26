package com.sellspark.SellsHRMS.notification.service.impl;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.organisation.OrganisationNotFoundException;
import com.sellspark.SellsHRMS.notification.dto.EmailConfigDTO;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.mapper.OrgEmailConfigMapper;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.notification.service.EmailConfigService;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

import jakarta.mail.internet.MimeMessage;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Properties;
import java.util.Set;

import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional // All public methods now use these settings
public class EmailConfigServiceImpl implements EmailConfigService {
        private final OrganisationEmailConfigRepository configRepo;
        private final OrganisationRepository orgRepo;
        private final OrgEmailConfigMapper emailConfigMapper;

        @Override
        public EmailConfigDTO saveConfig(EmailConfigDTO dto) {

                log.info("Saving SMTP configuration for org: {},{},{},{},{}", dto.getOrgId(), dto.getSmtpHost(),
                                dto.getSmtpPort(),
                                dto.getSmtpUsername());

                Organisation org = orgRepo.findById(dto.getOrgId())
                                .orElseThrow(() -> new OrganisationNotFoundException(dto.getOrgId()));

                boolean exists = configRepo.existsByOrgId(dto.getOrgId());

                OrgEmailConfig config;
                if (exists) {
                        // UPSERT: update existing row (org_id is the PK)
                        config = configRepo.findById(dto.getOrgId())
                                        .orElseThrow(() -> new ResourceNotFoundException(
                                                        "Email configuration not found for org: " + dto.getOrgId()));
                        config.setSmtpHost(dto.getSmtpHost());
                        config.setSmtpPort(dto.getSmtpPort());
                        config.setSmtpUsername(dto.getSmtpUsername());
                        if (shouldUpdatePassword(dto.getSmtpPassword())) {
                                config.setSmtpPassword(dto.getSmtpPassword());
                        }
                        config.setUseTls(dto.getUseTls());
                        if (dto.getUseSsl() != null) {
                                config.setUseSsl(dto.getUseSsl());
                        }
                        config.setFromEmail(dto.getFromEmail());
                        config.setFromName(dto.getFromName());
                        config.setDailyLimit(dto.getDailyLimit());
                        config.setHourlyLimit(dto.getHourlyLimit());
                        config.setIsActive(dto.getIsActive());
                        // Never touch sentToday, sentThisHour, lastResetAt, createdAt on update
                } else {
                        // CREATE: password is mandatory for a brand-new config
                        if (dto.getSmtpPassword() == null || dto.getSmtpPassword().isBlank()) {
                                throw new InvalidSMTPConfigException("Password is required for new email configuration");
                        }
                        config = OrgEmailConfig.builder()
                                        .organisation(org)
                                        .smtpHost(dto.getSmtpHost())
                                        .smtpPort(dto.getSmtpPort())
                                        .smtpUsername(dto.getSmtpUsername())
                                        .smtpPassword(dto.getSmtpPassword()) // will be encrypted by JPA converter
                                        .useTls(dto.getUseTls())
                                        .useSsl(dto.getUseSsl())
                                        .fromEmail(dto.getFromEmail())
                                        .fromName(dto.getFromName())
                                        .dailyLimit(dto.getDailyLimit())
                                        .hourlyLimit(dto.getHourlyLimit())
                                        .isActive(dto.getIsActive())
                                        .build();
                }
                return emailConfigMapper.toDto(configRepo.save(config));
        }

        @Override
        public EmailConfigDTO updateConfig(EmailConfigDTO dto) {

                OrgEmailConfig config = configRepo.findById(dto.getOrgId())
                                .orElseThrow(() -> new ResourceNotFoundException("Email configuration not found"));

                config.setSmtpHost(dto.getSmtpHost());
                config.setSmtpPort(dto.getSmtpPort());
                config.setSmtpUsername(dto.getSmtpUsername());
                // Only overwrite password when a real (non-sentinel) value is provided
                if (shouldUpdatePassword(dto.getSmtpPassword())) {
                        config.setSmtpPassword(dto.getSmtpPassword());
                }
                config.setUseTls(dto.getUseTls());
                if (dto.getUseSsl() != null) {
                        config.setUseSsl(dto.getUseSsl());
                }
                config.setFromEmail(dto.getFromEmail());
                config.setFromName(dto.getFromName());
                config.setDailyLimit(dto.getDailyLimit());
                config.setHourlyLimit(dto.getHourlyLimit());
                config.setIsActive(dto.getIsActive());

                return emailConfigMapper.toDto(configRepo.save(config));
        }

        @Override
        public EmailConfigDTO getActiveConfig(Long orgId) {
                // Settings page must also read an inactive config so it can be re-enabled.
                // Outbound mail keeps using findByOrgIdAndIsActiveTrue directly.
                OrgEmailConfig config = configRepo.findById(orgId)
                                .orElseThrow(() -> new InvalidSMTPConfigException(
                                                "No email configuration found for organization: " + orgId));
                EmailConfigDTO dto = emailConfigMapper.toDto(config);
                // Never expose the real (encrypted) password to the frontend. Return a sentinel
                // so the frontend knows to skip it on save and avoid double-encryption.
                dto.setSmtpPassword("********");
                dto.setHasExistingConfig(true);
                return dto;
        }

        /**
         * Test SMTP credentials without saving
         */

        @Override
        public boolean testSmtpConnection(EmailConfigDTO dto) {

                log.info("Testing SMTP connection for org: {},{},{},{}", dto.getOrgId(), dto.getSmtpHost(),
                                dto.getSmtpPort(),
                                dto.getSmtpUsername());
                JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
                mailSender.setHost(dto.getSmtpHost());
                mailSender.setPort(dto.getSmtpPort());
                mailSender.setUsername(dto.getSmtpUsername());
                mailSender.setPassword(dto.getSmtpPassword());

                Properties props = mailSender.getJavaMailProperties();
                props.put("mail.transport.protocol", "smtp");
                props.put("mail.smtp.auth", "true");

                // only use tls, ssl deprecated
                if (Boolean.TRUE.equals(dto.getUseTls())) {
                        props.put("mail.smtp.starttls.enable", true);
                }
                // Short timeouts for testing
                props.put("mail.smtp.connectiontimeout", "3000");
                props.put("mail.smtp.timeout", "3000");
                props.put("mail.debug", "true");

                try {
                        MimeMessage mimeMessage = mailSender.createMimeMessage();
                        MimeMessageHelper helper = new MimeMessageHelper(mimeMessage);
                        helper.setFrom(dto.getFromEmail());
                        helper.setTo("shivang.sellpark@gmail.com");
                        helper.setSubject("SMTP Connection Test - Sellspark HRMS");
                        helper.setText("This is a test email to verify SMTP configuration.");
                        mailSender.send(mimeMessage);
                        log.info("SMTP test successful for host: {} org: {}",
                                        dto.getSmtpHost(), dto.getOrgId());
                        return true;
                } catch (Exception e) {
                        log.error("SMTP test failed for org: {} - {}", dto.getOrgId(), e.getMessage());
                        throw new InvalidSMTPConfigException(
                                        "Failed to connect to SMTP server: " + e.getCause().getMessage() + " Cause2 "
                                                        + e.getMessage());
                }
        }

        /**
         * Returns true only when the supplied password is a real value that should be
         * persisted. Blank values and masked sentinels ("********", "••••••••",
         * "<unchanged>") mean "keep the existing password" and are skipped.
         */
        private boolean shouldUpdatePassword(String password) {
                if (password == null) {
                        return false;
                }
                String trimmed = password.trim();
                if (trimmed.isEmpty()) {
                        return false;
                }
                return !Set.of("********", "••••••••", "<unchanged>").contains(trimmed);
        }

}
