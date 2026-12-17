package com.sellspark.SellsHRMS.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;

/**
 * Activation point for the isolated Connect handoff token signer (Phase 2.12-A).
 *
 * <p><strong>Opt-in only.</strong> The beans exist only when {@code connect.signing.enabled=true}.
 * With the property absent — the default, and the state of every existing environment — this
 * configuration contributes nothing, so no current behaviour depends on a production key that has
 * not been provisioned.
 *
 * <p><strong>Fail closed at start-up.</strong> When the property is {@code true},
 * {@link ConnectSigningProperties#loadPrivateKey()} runs while the bean is created: missing or invalid
 * key configuration aborts start-up rather than producing a signer that cannot sign or, worse, signs
 * with an unintended key. There is no generated-key, environment-variable or symmetric fallback.
 *
 * <p><strong>Not wired.</strong> This task does not inject the signer into
 * {@code POST /api/hrms/connect-handoff} or any authentication flow.
 */
@Configuration
@ConditionalOnProperty(prefix = "connect.signing", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(ConnectSigningProperties.class)
public class ConnectSigningConfig {

    /**
     * Builds the signer from validated, externally supplied signing material.
     *
     * @param properties bound signing configuration
     * @return a signer pinned to RS256 and the configured key identifier
     * @throws IllegalStateException at start-up if the signing configuration is absent or invalid
     */
    @Bean
    public ConnectHandoffTokenSigner connectHandoffTokenSigner(ConnectSigningProperties properties) {
        return new ConnectHandoffTokenSigner(properties.loadPrivateKey(), properties.getKeyId());
    }
}
