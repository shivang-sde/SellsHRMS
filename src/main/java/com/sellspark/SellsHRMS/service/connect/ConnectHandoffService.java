package com.sellspark.SellsHRMS.service.connect;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffDecision;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffRequest;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * Evaluates {@code POST /api/hrms/connect-handoff} and issues the handoff token.
 *
 * <p><strong>Eligibility (PO-02 option (a)).</strong> The authenticated principal must be active and
 * belong to an active organisation. The organisation test is {@code Organisation.isActive} only;
 * licence expiry and document verification remain the servlet filter's existing gates.
 *
 * <p><strong>Order.</strong> Eligibility is evaluated before the request identifiers are compared, so
 * an ineligible principal never learns whether a guessed identifier would have matched. Both outcomes
 * are refusals, but the code returned is the eligibility code, not {@code identity_mismatch}.
 *
 * <p><strong>Identity.</strong> The only identity source is the already-resolved {@link UserPrincipal}.
 * Request values are parsed and compared; they never build a claim, and the signer accepts only a
 * principal. A mismatch or an unparseable identifier can therefore only cause rejection.
 *
 * <p><strong>Fail closed.</strong> Missing configuration (no signer bean) and signing failures produce
 * {@code 503 temporary_source_unavailable}; no unsigned, fallback-signed or partially issued token is
 * ever possible.
 */
@Service
public class ConnectHandoffService {

    private static final Logger log = LoggerFactory.getLogger(ConnectHandoffService.class);

    private final OrganisationRepository organisationRepository;
    private final Optional<ConnectHandoffTokenSigner> tokenSigner;

    public ConnectHandoffService(OrganisationRepository organisationRepository,
            Optional<ConnectHandoffTokenSigner> tokenSigner) {
        this.organisationRepository = organisationRepository;
        this.tokenSigner = tokenSigner;
    }

    /**
     * Evaluates a handoff request.
     *
     * @param principal     Authenticated HRMS principal, or {@code null} if unauthenticated.
     * @param request       Validated request payload.
     * @param correlationId Correlation identifier already normalised by the controller.
     * @return The decision to return to the caller.
     */
    public ConnectHandoffDecision evaluate(UserPrincipal principal,
            ConnectHandoffRequest request,
            String correlationId) {

        if (principal == null || principal.getId() == null || principal.getOrganisationId() == null) {
            // Unreachable once authorization has run: a resolved principal always carries both
            // identifiers (User.organisation_id is NOT NULL). Treat it as an internal inconsistency.
            log.error("connect-handoff rejected: authenticated principal incomplete correlationId={}", correlationId);
            return ConnectHandoffDecision.internalError(correlationId);
        }

        if (!principal.isActive()) {
            log.warn("connect-handoff rejected: principal inactive correlationId={} userId={}",
                    correlationId, principal.getId());
            return ConnectHandoffDecision.principalIneligible("Your HRMS account is not active.");
        }

        String systemRole = principal.getSystemRole();
        // Authorized organisation users (admins and employees) may launch Connect.
        // Connect still decides whether this user is a workspace admin or an ordinary member.
        if (!"ORG_ADMIN".equals(systemRole) && !"SUPER_ADMIN".equals(systemRole)
                && !"EMPLOYEE".equals(systemRole) && !"ACCOUNTANT".equals(systemRole)) {
            log.warn("connect-handoff rejected: principal ineligible correlationId={} userId={} systemRole={}",
                    correlationId, principal.getId(), systemRole);
            return ConnectHandoffDecision.principalIneligible("Your HRMS account is not eligible for Connect.");
        }

        Long organisationId = principal.getOrganisationId();
        Organisation organisation = organisationRepository.findById(organisationId).orElse(null);

        if (organisation == null || !Boolean.TRUE.equals(organisation.getIsActive())) {
            log.warn("connect-handoff rejected: organisation missing or inactive correlationId={} "
                    + "userId={} organisationId={}", correlationId, principal.getId(), organisationId);
            return ConnectHandoffDecision.principalIneligible("Your organisation is not active.");
        }

        Long requestedUserId = parseIdentifier(request.userId());
        Long requestedTenantId = parseIdentifier(request.tenantId());

        if (requestedUserId == null || requestedTenantId == null) {
            // Syntactically valid but outside the positive-long range; bean validation cannot see it.
            log.warn("connect-handoff rejected: unrepresentable identifier correlationId={} userId={}",
                    correlationId, principal.getId());
            return ConnectHandoffDecision.invalidRequest(
                    "userId and tenantId must be positive identifiers within range.");
        }

        // The authenticated principal wins. Client-supplied userId/tenantId may only confirm it,
        // never override it (Doc 19 section 7, "Authenticated principal authority").
        if (!principal.getId().equals(requestedUserId) || !organisationId.equals(requestedTenantId)) {
            log.warn("connect-handoff rejected: requested identity does not match authenticated principal "
                    + "correlationId={} principalUserId={} principalOrganisationId={}",
                    correlationId, principal.getId(), organisationId);
            return ConnectHandoffDecision.identityMismatch();
        }

        return tokenSigner.map(signer -> issue(signer, principal, correlationId))
                .orElseGet(() -> {
                    log.error("connect-handoff rejected: signing component not activated correlationId={} "
                            + "userId={} organisationId={}", correlationId, principal.getId(), organisationId);
                    return ConnectHandoffDecision.signingUnavailable();
                });
    }

    private ConnectHandoffDecision issue(ConnectHandoffTokenSigner signer, UserPrincipal principal,
            String correlationId) {
        try {
            SignedConnectHandoffToken signed = signer.sign(principal);
            log.info("connect-handoff issued jti={} correlationId={} userId={} organisationId={}",
                    signed.tokenId(), correlationId, principal.getId(), principal.getOrganisationId());
            return ConnectHandoffDecision.success(signed);
        } catch (RuntimeException ex) {
            // The cause is not logged: JOSE and crypto messages can quote key or claim material.
            log.error("connect-handoff rejected: signing failed correlationId={} userId={} organisationId={}",
                    correlationId, principal.getId(), principal.getOrganisationId());
            return ConnectHandoffDecision.signingUnavailable();
        }
    }

    /**
     * Parses a validated decimal identifier.
     *
     * @param value canonical positive decimal that already passed bean validation
     * @return the value, or {@code null} when it does not fit a positive {@code long}
     */
    private static Long parseIdentifier(String value) {
        if (value == null) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value);
            return parsed > 0L ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
