package com.sellspark.SellsHRMS.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;

import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;

/**
 * Tests the activation boundary of the isolated signer: nothing exists unless an operator opts in,
 * and opting in without usable signing material aborts start-up instead of degrading.
 */
class ConnectSigningConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(ConnectSigningConfig.class);

    @TempDir
    Path tempDir;

    private static KeyPair keyPair;

    @BeforeAll
    static void generateEphemeralKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @Test
    void contributesNoBeansWhenPropertyIsAbsent() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(ConnectHandoffTokenSigner.class);
            assertThat(context).doesNotHaveBean(ConnectSigningProperties.class);
        });
    }

    @Test
    void contributesNoBeansWhenExplicitlyDisabled() {
        runner.withPropertyValues("connect.signing.enabled=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(ConnectHandoffTokenSigner.class);
        });
    }

    @Test
    void failsClosedWhenActivatedWithoutKeyConfiguration() {
        runner.withPropertyValues("connect.signing.enabled=true").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseMessage("connect.signing.key-path is required: the RSA private key must come "
                            + "from an external secret store or a mounted read-only key file");
        });
    }

    @Test
    void failsClosedWhenActivatedWithAMissingKeyFile() {
        runner.withPropertyValues(
                        "connect.signing.enabled=true",
                        "connect.signing.key-path=" + tempDir.resolve("absent.pem"),
                        "connect.signing.key-id=hrms-signing-2026-12")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("does not exist");
                });
    }

    @Test
    void buildsWorkingSignerWhenActivatedWithValidKey() throws Exception {
        Path keyFile = writePem();

        runner.withPropertyValues(
                        "connect.signing.enabled=true",
                        "connect.signing.key-path=" + keyFile,
                        "connect.signing.key-id=hrms-signing-2026-12")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ConnectHandoffTokenSigner.class);

                    ConnectHandoffTokenSigner signer = context.getBean(ConnectHandoffTokenSigner.class);
                    String token = signer.sign(UserPrincipal.builder()
                                    .id(7L)
                                    .organisationId(10L)
                                    .systemRole("ORG_ADMIN")
                                    .active(true)
                                    .build())
                            .token();

                    SignedJWT jwt = SignedJWT.parse(token);
                    assertThat(jwt.getHeader().getKeyID()).isEqualTo("hrms-signing-2026-12");
                    assertThat(jwt.verify(new RSASSAVerifier((RSAPublicKey) keyPair.getPublic()))).isTrue();
                });
    }

    @Test
    void doesNotAffectTheExistingHandoffPlaceholder() {
        // The Phase 2.7 endpoint remains a fail-closed placeholder: this configuration adds a signer
        // bean and never injects it, so no endpoint behaviour changes when signing is enabled.
        assertThat(ConnectSigningConfig.class.getDeclaredMethods())
                .extracting(method -> method.getReturnType().getName())
                .containsExactly(ConnectHandoffTokenSigner.class.getName());
    }

    private Path writePem() throws IOException {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'})
                .encodeToString(((PrivateKey) keyPair.getPrivate()).getEncoded());
        String pem = "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
        Path file = tempDir.resolve("signing-key.pem");
        Files.write(file, pem.getBytes(StandardCharsets.US_ASCII));
        return file;
    }
}
