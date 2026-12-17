package com.sellspark.SellsHRMS.controller.api.connect;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffError;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffRequest;
import com.sellspark.SellsHRMS.service.connect.HandoffCorrelationId;

/**
 * Verifies the scoped error surface of the handoff endpoint: two fields, approved lower-snake codes,
 * the correlation header echoed on every response, and no framework-style seven-field body.
 */
class ConnectHandoffErrorAdviceTest {

    private final ConnectHandoffErrorAdvice advice = new ConnectHandoffErrorAdvice();

    @Test
    void wrongAuthorityBecomesInsufficientAuthorities() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        ResponseEntity<ConnectHandoffError> response =
                advice.handleAccessDenied(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error()).isEqualTo("insufficient_authorities");
        assertThat(response.getHeaders().getFirst(HandoffCorrelationId.HEADER)).isNotNull();
    }

    @Test
    void validationFailureBecomesInvalidRequestWithTheFieldMessage() throws Exception {
        MethodParameter parameter = new MethodParameter(
                ConnectHandoffController.class.getMethod("createHandoff", UserPrincipal.class,
                        ConnectHandoffRequest.class, String.class),
                1);
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "connectHandoffRequest");
        bindingResult.addError(new FieldError("connectHandoffRequest", "userId",
                "userId is required"));
        MethodArgumentNotValidException ex =
                new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ConnectHandoffError> response =
                advice.handleInvalidBody(ex, new MockHttpServletRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error()).isEqualTo("invalid_request");
        assertThat(response.getBody().message()).isEqualTo("userId is required");
    }

    @Test
    void unreadableBodyBecomesInvalidRequest() {
        ResponseEntity<ConnectHandoffError> response = advice.handleUnreadableBody(
                new MockHttpServletRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error()).isEqualTo("invalid_request");
    }

    @Test
    void unsupportedContentTypeBecomesInvalidRequestNotAFrameworkBody() {
        ResponseEntity<ConnectHandoffError> response = advice.handleUnsupportedMediaType(
                new MockHttpServletRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error()).isEqualTo("invalid_request");
    }

    @Test
    void unexpectedFailureBecomesInternalErrorCarryingOnlyTheCorrelationId() {
        ResponseEntity<ConnectHandoffError> response = advice.handleUnexpected(
                new IllegalStateException("database password was rejected"), new MockHttpServletRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error()).isEqualTo("internal_error");
        assertThat(response.getBody().message()).contains("Correlation id:");
        assertThat(response.getBody().message()).doesNotContain("database password");
    }

    @Test
    void echoesACanonicalCorrelationIdAndGeneratesOneWhenMalformed() {
        String canonical = UUID.randomUUID().toString();
        MockHttpServletRequest supplied = new MockHttpServletRequest();
        supplied.addHeader(HandoffCorrelationId.HEADER, canonical);

        MockHttpServletRequest malformed = new MockHttpServletRequest();
        malformed.addHeader(HandoffCorrelationId.HEADER, "not-a-uuid injected=1");

        assertThat(advice.handleAccessDenied(supplied).getHeaders()
                .getFirst(HandoffCorrelationId.HEADER)).isEqualTo(canonical);

        String generated = advice.handleAccessDenied(malformed).getHeaders()
                .getFirst(HandoffCorrelationId.HEADER);
        assertThat(generated).isNotNull();
        assertThat(UUID.fromString(generated).toString()).isEqualTo(generated);
    }
}
