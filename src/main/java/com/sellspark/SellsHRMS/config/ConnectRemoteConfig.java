package com.sellspark.SellsHRMS.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.sellspark.SellsHRMS.service.connect.ConnectRemoteConsentSigner;

/** Binds {@link ConnectRemoteProperties}; creates the consent signer only when signing is enabled. */
@Configuration
@EnableConfigurationProperties(ConnectRemoteProperties.class)
public class ConnectRemoteConfig {

    @Bean
    @ConditionalOnProperty(prefix = "connect.signing", name = "enabled", havingValue = "true")
    public ConnectRemoteConsentSigner connectRemoteConsentSigner(ConnectSigningProperties properties) {
        return new ConnectRemoteConsentSigner(properties.loadPrivateKey(), properties.resolvedKeyId());
    }
}
