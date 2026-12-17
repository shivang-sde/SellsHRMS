package com.sellspark.SellsHRMS.dto.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Guards the approved error-code contract after the PO-13 closure correction: every approved code is
 * lower snake, {@code no_principal} stays available as the temporary 503 alias, and no uppercase
 * legacy value ({@code NO_PRINCIPAL}, {@code UNVERIFIED_IDENTITY}) is emitted.
 */
class ConnectHandoffErrorCodeContractTest {

    private static final Set<String> APPROVED_CODES = Set.of(
            ConnectHandoffErrorCodes.INVALID_SERVICE_AUTHENTICATION,
            ConnectHandoffErrorCodes.INSUFFICIENT_AUTHORITIES,
            ConnectHandoffErrorCodes.PRINCIPAL_INELIGIBLE,
            ConnectHandoffErrorCodes.IDENTITY_MISMATCH,
            ConnectHandoffErrorCodes.INVALID_REQUEST,
            ConnectHandoffErrorCodes.NO_PRINCIPAL,
            ConnectHandoffErrorCodes.TEMPORARY_SOURCE_UNAVAILABLE,
            ConnectHandoffErrorCodes.INTERNAL_ERROR);

    @Test
    void allApprovedCodesAreLowerSnake() {
        for (String code : APPROVED_CODES) {
            assertThat(code).matches("[a-z][a-z0-9_]*");
        }
    }

    @Test
    void noPrincipalAliasIsTheTemporaryFiveZeroThreeCode() {
        assertThat(ConnectHandoffErrorCodes.NO_PRINCIPAL).isEqualTo("no_principal");
        assertThat(ConnectHandoffErrorCodes.NO_PRINCIPAL)
                .isNotEqualTo(ConnectHandoffErrorCodes.INVALID_SERVICE_AUTHENTICATION);
        assertThat(ConnectHandoffErrorCodes.NO_PRINCIPAL)
                .isNotEqualTo(ConnectHandoffErrorCodes.INTERNAL_ERROR);
    }

    @Test
    void noUppercaseLegacyValueIsExposed() throws Exception {
        for (Field field : ConnectHandoffErrorCodes.class.getDeclaredFields()) {
            if (!field.getType().equals(String.class) || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            Object value = field.get(null);
            if (value instanceof String s) {
                assertThat(s).isNotEqualTo("NO_PRINCIPAL");
                assertThat(s).isNotEqualTo("UNVERIFIED_IDENTITY");
            }
        }
        // The retired alias constant must not exist at all.
        assertThatThrownBy(() -> ConnectHandoffErrorCodes.class.getField("LEGACY_NO_PRINCIPAL_ALIAS"))
                .isInstanceOf(NoSuchFieldException.class);
    }

    @Test
    void missingSessionAndMissingPrincipalAreDistinct() {
        assertThat(ConnectHandoffErrorCodes.INVALID_SERVICE_AUTHENTICATION).isEqualTo("invalid_service_authentication");
        assertThat(ConnectHandoffErrorCodes.NO_PRINCIPAL).isEqualTo("no_principal");
        assertThat(ConnectHandoffErrorCodes.INVALID_SERVICE_AUTHENTICATION)
                .isNotEqualTo(ConnectHandoffErrorCodes.NO_PRINCIPAL);
    }

    @Test
    void incompletePrincipalIsInternalError() {
        assertThat(ConnectHandoffErrorCodes.INTERNAL_ERROR).isEqualTo("internal_error");
    }
}