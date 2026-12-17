package com.sellspark.SellsHRMS.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateKey;
import java.util.Base64;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Fail-closed tests for the Connect signing configuration.
 *
 * <p>The key pair is generated in memory and written to a JUnit temporary directory; nothing is added
 * to the repository and no production key is created.
 */
class ConnectSigningPropertiesTest {

    private static final String KEY_ID = "hrms-signing-2026-12";

    @TempDir
    Path tempDir;

    private static KeyPair keyPair;
    private static KeyPair weakKeyPair;

    @BeforeAll
    static void generateEphemeralKeyPairs() throws GeneralSecurityException {
        keyPair = generateRsaKeyPair(2048);
        weakKeyPair = generateRsaKeyPair(1024);
    }

    @Test
    void loadsConfiguredPkcs8PemKey() throws Exception {
        Path keyFile = writePem("signing-key.pem", keyPair.getPrivate());

        RSAPrivateKey loaded = properties(keyFile).loadPrivateKey();

        assertThat(loaded.getModulus()).isEqualTo(((RSAPrivateKey) keyPair.getPrivate()).getModulus());
    }

    @Test
    void loadsBareDerKeyMaterialWithoutPemArmour() throws Exception {
        Path keyFile = writeBytes("signing-key.der", keyPair.getPrivate().getEncoded());

        RSAPrivateKey loaded = properties(keyFile).loadPrivateKey();

        assertThat(loaded.getModulus()).isEqualTo(((RSAPrivateKey) keyPair.getPrivate()).getModulus());
    }

    @Test
    void failsClosedWhenSigningIsNotEnabled() {
        ConnectSigningProperties properties = properties(writeBytesQuietly("k.pem", new byte[] {1}));
        properties.setEnabled(false);

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connect.signing.enabled");
    }

    @Test
    void failsClosedWhenKeyPathIsAbsent() {
        ConnectSigningProperties properties = properties(null);

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connect.signing.key-path");
    }

    @Test
    void failsClosedWhenKeyIdIsAbsent() throws Exception {
        ConnectSigningProperties properties = properties(writePem("signing-key.pem", keyPair.getPrivate()));
        properties.setKeyId("  ");

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connect.signing.key-id");
    }

    @Test
    void rejectsKeyIdWithWhitespaceOrControlCharacters() throws Exception {
        ConnectSigningProperties withNewline =
                properties(writePem("signing-key.pem", keyPair.getPrivate()));
        withNewline.setKeyId("kid\nX-Injected: 1");

        assertThatThrownBy(withNewline::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connect.signing.key-id");
    }

    @Test
    void rejectsOversizedKeyId() throws Exception {
        ConnectSigningProperties properties = properties(writePem("signing-key.pem", keyPair.getPrivate()));
        properties.setKeyId("k".repeat(129));

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connect.signing.key-id");
    }

    @Test
    void stripsSurroundingWhitespaceFromKeyId() throws Exception {
        ConnectSigningProperties properties = properties(writePem("signing-key.pem", keyPair.getPrivate()));
        properties.setKeyId("  " + KEY_ID + " ");

        assertThat(properties.resolvedKeyId()).isEqualTo(KEY_ID);
    }

    @Test
    void rejectsAnyAlgorithmOtherThanRs256() {
        ConnectSigningProperties properties = properties(writeBytesQuietly("k.pem", new byte[] {1}));
        properties.setAlgorithm("HS256");

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("RS256");
    }

    @Test
    void rejectsAlgorithmNamesThatOnlyDifferInCase() {
        ConnectSigningProperties properties = properties(writeBytesQuietly("k.pem", new byte[] {1}));
        properties.setAlgorithm("rs256");

        assertThatThrownBy(properties::loadPrivateKey).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void failsClosedWhenKeyFileDoesNotExist() {
        ConnectSigningProperties properties = properties(tempDir.resolve("absent.pem"));

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("does not exist");
    }

    @Test
    void failsClosedWhenKeyPathIsADirectory() throws Exception {
        Path directory = Files.createDirectory(tempDir.resolve("keys"));
        ConnectSigningProperties properties = properties(directory);

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("regular file");
    }

    @Test
    void failsClosedWhenKeyFileIsEmpty() throws Exception {
        ConnectSigningProperties properties = properties(writeBytes("empty.pem", new byte[0]));

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty");
    }

    @Test
    void failsClosedWhenKeyFileIsNotKeyMaterial() throws Exception {
        ConnectSigningProperties properties = properties(writeText("secret.txt", "correct-horse-battery-staple"));

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8 RSA private key");
    }

    @Test
    void rejectsEncryptedPrivateKeyFiles() throws Exception {
        String encrypted = "-----BEGIN ENCRYPTED PRIVATE KEY-----\nMIIB\n-----END ENCRYPTED PRIVATE KEY-----\n";
        ConnectSigningProperties properties = properties(writeText("encrypted.pem", encrypted));

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8");
    }

    @Test
    void rejectsPkcs1PrivateKeyFiles() throws Exception {
        String pkcs1 = "-----BEGIN RSA PRIVATE KEY-----\nMIIB\n-----END RSA PRIVATE KEY-----\n";
        ConnectSigningProperties properties = properties(writeText("pkcs1.pem", pkcs1));

        assertThatThrownBy(properties::loadPrivateKey).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsCertificateFiles() throws Exception {
        String certificate = "-----BEGIN CERTIFICATE-----\nMIIB\n-----END CERTIFICATE-----\n";
        ConnectSigningProperties properties = properties(writeText("certificate.pem", certificate));

        assertThatThrownBy(properties::loadPrivateKey).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsKeysWeakerThanTwoThousandAndFortyEightBits() throws Exception {
        ConnectSigningProperties properties = properties(writePem("weak.pem", weakKeyPair.getPrivate()));

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2048 bits");
    }

    @Test
    void rejectsOversizedKeyFiles() throws Exception {
        Path oversized = writeText("huge.pem", "A".repeat(70 * 1024));
        ConnectSigningProperties properties = properties(oversized);

        assertThatThrownBy(properties::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("larger than");
    }

    @Test
    void neverEchoesKeyMaterialInFailureMessages() throws Exception {
        Path keyFile = writePem("signing-key.pem", keyPair.getPrivate());
        String encoded = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());

        ConnectSigningProperties invalidAlgorithm = properties(keyFile);
        invalidAlgorithm.setAlgorithm("HS256");

        assertThatThrownBy(invalidAlgorithm::loadPrivateKey)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining(encoded);
        assertThat(assertionMessage(properties(tempDir.resolve("absent.pem")))).doesNotContain(encoded);
    }

    private static String assertionMessage(ConnectSigningProperties properties) {
        try {
            properties.loadPrivateKey();
            return "";
        } catch (IllegalStateException ex) {
            return ex.getMessage();
        }
    }

    private ConnectSigningProperties properties(Path keyFile) {
        ConnectSigningProperties properties = new ConnectSigningProperties();
        properties.setEnabled(true);
        properties.setKeyId(KEY_ID);
        if (keyFile != null) {
            properties.setKeyPath(keyFile.toString());
        }
        return properties;
    }

    private Path writePem(String name, PrivateKey key) throws IOException {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(key.getEncoded());
        String pem = "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
        return writeText(name, pem);
    }

    private Path writeText(String name, String content) throws IOException {
        return writeBytes(name, content.getBytes(StandardCharsets.US_ASCII));
    }

    private Path writeBytes(String name, byte[] content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.write(file, content);
        return file;
    }

    private Path writeBytesQuietly(String name, byte[] content) {
        try {
            return writeBytes(name, content);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static KeyPair generateRsaKeyPair(int bits) throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }
}
