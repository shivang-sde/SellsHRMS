package com.sellspark.SellsHRMS.controller.api.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffRequest;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffSuccess;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffService;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;

/**
 * Verifies the contract authorization rule for {@code POST /api/hrms/connect-handoff}
 * ({@code ORG_ADMIN}/{@code SUPER_ADMIN} only) against real method security, since a standalone
 * MockMvc setup does not apply {@code @PreAuthorize}.
 *
 * <p>The signer is real, backed by an ephemeral in-memory RSA key pair: the assertion is that both
 * approved roles reach actual issuance, not merely a non-error response.
 */
@SpringJUnitConfig(ConnectHandoffAuthorizationTest.Config.class)
class ConnectHandoffAuthorizationTest {

    @Configuration
    @EnableMethodSecurity(prePostEnabled = true)
    static class Config {

        @Bean
        OrganisationRepository organisationRepository() {
            return mock(OrganisationRepository.class);
        }

        @Bean
        ConnectHandoffTokenSigner connectHandoffTokenSigner() throws GeneralSecurityException {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new ConnectHandoffTokenSigner(
                    (RSAPrivateKey) keyPair.getPrivate(), "hrms-test-key");
        }

        @Bean
        ConnectHandoffService connectHandoffService(OrganisationRepository organisationRepository,
                ConnectHandoffTokenSigner connectHandoffTokenSigner) {
            return new ConnectHandoffService(organisationRepository,
                    Optional.of(connectHandoffTokenSigner));
        }

        @Bean
        ConnectHandoffController connectHandoffController(ConnectHandoffService connectHandoffService) {
            return new ConnectHandoffController(connectHandoffService);
        }
    }

    private static final ConnectHandoffRequest VALID_REQUEST =
            new ConnectHandoffRequest("7", "10", null, null);

    @Autowired
    private ConnectHandoffController controller;

    @Autowired
    private OrganisationRepository organisationRepository;

    @BeforeEach
    void activeOrganisation() {
        when(organisationRepository.findById(10L))
                .thenReturn(Optional.of(Organisation.builder()
                        .id(10L)
                        .name("Active Org")
                        .isActive(true)
                        .build()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void employeeAuthorityCannotInvokeHandoff() {
        authenticate("EMPLOYEE");

        assertThatThrownBy(() -> controller.createHandoff(principal(), VALID_REQUEST, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void orgAdminReceivesASignedToken() {
        authenticate("ORG_ADMIN");

        ResponseEntity<Object> response = controller.createHandoff(principal(), VALID_REQUEST, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isInstanceOf(ConnectHandoffSuccess.class);
        ConnectHandoffSuccess body = (ConnectHandoffSuccess) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.handoffToken()).contains(".");
        assertThat(body.expiresInSeconds()).isEqualTo(300L);
    }

    @Test
    void superAdminReceivesASignedToken() {
        authenticate("SUPER_ADMIN");

        ResponseEntity<Object> response = controller.createHandoff(principal(), VALID_REQUEST, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isInstanceOf(ConnectHandoffSuccess.class);
    }

    private static void authenticate(String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal(), null, List.of(new SimpleGrantedAuthority(authority))));
    }

    private static UserPrincipal principal() {
        return UserPrincipal.builder()
                .id(7L)
                .organisationId(10L)
                .systemRole("ORG_ADMIN")
                .active(true)
                .build();
    }
}
