package com.sellspark.SellsHRMS.controller.api.connect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffDecision;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffError;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffRequest;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffSuccess;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffService;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;
import com.sellspark.SellsHRMS.service.connect.HandoffCorrelationId;
import com.sellspark.SellsHRMS.service.connect.SignedConnectHandoffToken;

import jakarta.validation.Valid;

/**
 * {@code POST /api/hrms/connect-handoff} — issues the HRMS&rarr;Connect handoff token.
 *
 * <p><strong>Contract.</strong> Frozen contract section 2 requires HRMS authentication with
 * {@code ORG_ADMIN}/{@code SUPER_ADMIN}, the payload {@code {userId, tenantId, workspaceId?, scope?}},
 * the success body {@code {handoffToken, expiresInSeconds}} ({@code redirectUri} omitted until an
 * approved source exists) and failures shaped {@code {error, message}} with lower-snake codes.
 * Correlation identifiers follow section 4.5/4.6 of Doc 19 and are echoed on every response.
 *
 * <p><strong>Security.</strong> The authenticated HRMS principal is authoritative; request-supplied
 * identifiers can only cause rejection. No cookie, session or authentication state is created, and no
 * token, secret or raw claim is ever logged.
 */
@RestController
@RequestMapping("/api/hrms")
public class ConnectHandoffController {

    /** Header carrying the handoff correlation identifier, as used by the Connect exchange flow. */
    public static final String CORRELATION_ID_HEADER = HandoffCorrelationId.HEADER;

    private static final Logger log = LoggerFactory.getLogger(ConnectHandoffController.class);

    private final ConnectHandoffService connectHandoffService;

    public ConnectHandoffController(ConnectHandoffService connectHandoffService) {
        this.connectHandoffService = connectHandoffService;
    }

    /**
     * Handles a handoff request.
     *
     * @param principal     authenticated HRMS principal
     * @param request       contract payload, validated before use
     * @param correlationId optional caller correlation identifier
     * @return the signed token on success, or a contract-shaped error response
     */
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    @PostMapping("/connect-handoff")
    public ResponseEntity<Object> createHandoff(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ConnectHandoffRequest request,
            @RequestHeader(name = CORRELATION_ID_HEADER, required = false) String correlationId) {

        String correlation = HandoffCorrelationId.normalise(correlationId);

        // Nothing is written to the session or security context here: issuance must leave no
        // authentication state behind, and a failure must leave no partial state either.
        ConnectHandoffDecision decision = connectHandoffService.evaluate(principal, request, correlation);

        if (!decision.isFailure()) {
            SignedConnectHandoffToken signed = decision.token();

            // Only non-secret identifiers are logged; never the token, signature or claim object.
            log.info("connect-handoff outcome=SUCCESS jti={} correlationId={}",
                    signed.tokenId(), correlation);

            return ResponseEntity.ok()
                    .header(CORRELATION_ID_HEADER, correlation)
                    .body(new ConnectHandoffSuccess(signed.token(), ConnectHandoffTokenSigner.TOKEN_TTL_SECONDS));
        }

        log.info("connect-handoff outcome=FAILURE error={} correlationId={}",
                decision.error(), correlation);

        return ResponseEntity.status(decision.status())
                .header(CORRELATION_ID_HEADER, correlation)
                .body(new ConnectHandoffError(decision.error(), decision.message()));
    }
}
