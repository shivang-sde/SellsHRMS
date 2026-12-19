package com.sellspark.SellsHRMS.service.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffDecision;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffRequest;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * Service-level tests for eligibility, ordering and fail-closed issuance.
 *
 * <p>These cases are unreachable through the servlet filter (which refuses earlier), so they are
 * asserted here: the service must still behave correctly when called directly or when the filter's
 * organisation checks are relaxed in a future change.
 */
class ConnectHandoffEligibilityTest {

    private static final long USER_ID = 7L;
    private static final long ORGANISATION_ID = 10L;

    private static ConnectHandoffTokenSigner realSigner;

    private OrganisationRepository repository;

    @BeforeAll
    static void generateEphemeralKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        realSigner = new ConnectHandoffTokenSigner(
                (RSAPrivateKey) keyPair.getPrivate(), "hrms-test-key");
    }

    @BeforeEach
    void setUp() {
        repository = mock(OrganisationRepository.class);
        when(repository.findById(ORGANISATION_ID))
                .thenReturn(Optional.of(Organisation.builder()
                        .id(ORGANISATION_ID)
                        .name("Active Org")
                        .isActive(true)
                        .build()));
    }

    @Test
    void eligiblePrincipalReceivesAToken() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true), request("7", "10"), "corr");

        assertThat(decision.isFailure()).isFalse();
        assertThat(decision.status()).isEqualTo(HttpStatus.OK);
        assertThat(decision.token()).isNotNull();
        assertThat(decision.token().tokenId()).isNotBlank();
        assertThat(decision.token().token()).contains(".");
    }

    @Test
    void activeEmployeeReceivesAToken() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true, "EMPLOYEE"), request("7", "10"), "corr");

        assertThat(decision.isFailure()).isFalse();
        assertThat(decision.status()).isEqualTo(HttpStatus.OK);
        assertThat(decision.token()).isNotNull();
    }

    @Test
    void unsupportedSystemAccountIsIneligible() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true, "SYSTEM_ACCOUNT"), request("7", "10"), "corr");

        assertThat(decision.status()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(decision.error()).isEqualTo("principal_ineligible");
    }

    @Test
    void inactivePrincipalIsIneligibleAndTheOrganisationIsNeverRead() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(false), request("7", "10"), "corr");

        assertThat(decision.status()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(decision.error()).isEqualTo("principal_ineligible");
        assertThat(decision.token()).isNull();
        verifyNoInteractions(repository);
    }

    @Test
    void missingOrganisationIsIneligible() {
        when(repository.findById(ORGANISATION_ID)).thenReturn(Optional.empty());

        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true), request("7", "10"), "corr");

        assertThat(decision.error()).isEqualTo("principal_ineligible");
    }

    @Test
    void inactiveOrganisationIsIneligible() {
        when(repository.findById(ORGANISATION_ID))
                .thenReturn(Optional.of(Organisation.builder()
                        .id(ORGANISATION_ID)
                        .name("Inactive Org")
                        .isActive(false)
                        .subscriptionStatus(Organisation.SubscriptionStatus.SUSPENDED)
                        .build()));

        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true), request("7", "10"), "corr");

        assertThat(decision.error()).isEqualTo("principal_ineligible");
        assertThat(decision.message()).isEqualTo("Your organisation is not active.");
    }

    @Test
    void subscriptionStatusAloneIsNotAnEligibilityFact() {
        // PO-02 names Organisation.isActive only; the filter owns licence/status gates.
        when(repository.findById(ORGANISATION_ID))
                .thenReturn(Optional.of(Organisation.builder()
                        .id(ORGANISATION_ID)
                        .name("Suspended Subscription but Active")
                        .isActive(true)
                        .subscriptionStatus(Organisation.SubscriptionStatus.SUSPENDED)
                        .build()));

        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true), request("7", "10"), "corr");

        assertThat(decision.isFailure()).isFalse();
    }

    @Test
    void eligibilityIsEvaluatedBeforeTheIdentityComparison() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(false), request("999", "999"), "corr");

        assertThat(decision.error()).isEqualTo("principal_ineligible");
        assertThat(decision.error()).isNotEqualTo("identity_mismatch");
    }

    @Test
    void mismatchedIdentifiersAreIdentityMismatch() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true), request("8", "10"), "corr");

        assertThat(decision.status()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(decision.error()).isEqualTo("identity_mismatch");
        assertThat(decision.token()).isNull();
    }

    @Test
    void unrepresentableIdentifierIsInvalidRequest() {
        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(principal(true), request("9999999999999999999", "10"), "corr");

        assertThat(decision.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(decision.error()).isEqualTo("invalid_request");
        assertThat(decision.token()).isNull();
    }

    @Test
    void missingSignerFailsClosedWithoutIssuing() {
        ConnectHandoffDecision decision = service(Optional.empty())
                .evaluate(principal(true), request("7", "10"), "corr");

        assertThat(decision.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(decision.error()).isEqualTo("temporary_source_unavailable");
        assertThat(decision.token()).isNull();
    }

    @Test
    void signingFailureFailsClosedWithoutIssuing() {
        ConnectHandoffTokenSigner failing = mock(ConnectHandoffTokenSigner.class);
        when(failing.sign(any())).thenThrow(new IllegalStateException("key store unavailable"));

        ConnectHandoffDecision decision = service(Optional.of(failing))
                .evaluate(principal(true), request("7", "10"), "corr");

        assertThat(decision.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(decision.error()).isEqualTo("temporary_source_unavailable");
        assertThat(decision.token()).isNull();
    }

    @Test
    void identityMismatchIsCheckedBeforeSigning() {
        ConnectHandoffTokenSigner signer = mock(ConnectHandoffTokenSigner.class);

        service(Optional.of(signer)).evaluate(principal(true), request("8", "10"), "corr");

        verify(signer, never()).sign(any());
    }

    @Test
    void incompletePrincipalIsInternalError() {
        UserPrincipal incomplete = UserPrincipal.builder()
                .id(USER_ID)
                .organisationId(null)
                .active(true)
                .build();

        ConnectHandoffDecision decision = service(Optional.of(realSigner))
                .evaluate(incomplete, request("7", "10"), "corr-" + UUID.randomUUID());

        assertThat(decision.status()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(decision.error()).isEqualTo("internal_error");
        assertThat(decision.message()).contains("Correlation id:");
        verify(repository, never()).findById(any());
    }

    private ConnectHandoffService service(Optional<ConnectHandoffTokenSigner> signer) {
        return new ConnectHandoffService(repository, signer);
    }

    private static ConnectHandoffRequest request(String userId, String tenantId) {
        return new ConnectHandoffRequest(userId, tenantId, null, null);
    }

    private static UserPrincipal principal(boolean active) {
        return principal(active, "ORG_ADMIN");
    }

    private static UserPrincipal principal(boolean active, String role) {
        return UserPrincipal.builder()
                .id(USER_ID)
                .organisationId(ORGANISATION_ID)
                .systemRole(role)
                .email("admin@sellspark.test")
                .active(active)
                .build();
    }
}
