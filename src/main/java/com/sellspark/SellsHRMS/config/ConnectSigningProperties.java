package com.sellspark.SellsHRMS.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Signing configuration for the Connect handoff token (PO-08 option (a), Phase 2.12-A).
 *
 * <p><strong>Isolation.</strong> This holder is only bound when {@code connect.signing.enabled} is
 * {@code true}; see {@link ConnectSigningConfig}. Nothing in the existing application reads it, so an
 * unprovisioned production key cannot affect current behaviour.
 *
 * <p><strong>Sources allowed.</strong> Exactly one: a private key file that an operator has mounted
 * read-only (or placed by an external secret store). Key material is deliberately not readable from
 * {@code application.yml}, the repository, an environment variable, or a start-up generation step —
 * options (b), (c) and (d) were not approved.
 *
 * <p><strong>Fail closed.</strong> {@link #loadPrivateKey()} throws {@link IllegalStateException} when
 * any required value is absent or invalid, when the material is not an RSA private key of at least
 * 2048 bits, or when the configured algorithm is not exactly {@code RS256}. Nothing falls back to a
 * generated key or to a symmetric algorithm.
 *
 * <p><strong>Never logged.</strong> No method here writes key material, a path is mentioned in
 * messages only, and exception causes are suppressed where a parser message could echo the input.
 *
 * <p>Relaxed binding: {@code CONNECT_SIGNING_ENABLED}, {@code CONNECT_SIGNING_KEY_PATH},
 * {@code CONNECT_SIGNING_KEY_ID}, {@code CONNECT_SIGNING_ALGORITHM}.
 */
@ConfigurationProperties(prefix = "connect.signing")
public class ConnectSigningProperties {

    /** The only approved signing algorithm. A symmetric algorithm is not permitted. */
    public static final String APPROVED_ALGORITHM = "RS256";

    /** Minimum RSA modulus length, per the approved asymmetric-signing decision. */
    public static final int MIN_RSA_KEY_BITS = 2048;

    /** Rejects oversized input before it is parsed. Far larger than any PKCS#8 RSA key. */
    private static final long MAX_KEY_FILE_BYTES = 64L * 1024L;

    private static final int MAX_KEY_ID_LENGTH = 128;

    /** Opaque, header-safe, non-secret key identifier. */
    private static final Pattern KEY_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._:-]+$");

    private static final String PEM_BEGIN = "-----BEGIN PRIVATE KEY-----";
    private static final String PEM_END = "-----END PRIVATE KEY-----";
    private static final String PEM_MARKER = "-----BEGIN";

    /** Whether the signing component is activated. Absent means inactive. */
    private boolean enabled;

    /** Filesystem path of the read-only PKCS#8 RSA private key file. */
    private String keyPath;

    /** Value emitted in the JWT {@code kid} header. */
    private String keyId;

    /** Configured algorithm. Only {@link #APPROVED_ALGORITHM} is accepted. */
    private String algorithm = APPROVED_ALGORITHM;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getKeyPath() {
        return keyPath;
    }

    public void setKeyPath(String keyPath) {
        this.keyPath = keyPath;
    }

    public String getKeyId() {
        return keyId;
    }

    public void setKeyId(String keyId) {
        this.keyId = keyId;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    /**
     * Validates the configuration and loads the RSA private key.
     *
     * @return the configured signing key
     * @throws IllegalStateException if the component is not enabled, a required value is absent, or
     *                               the material is not an acceptable RS256 signing key
     */
    public RSAPrivateKey loadPrivateKey() {
        validate();
        byte[] keyMaterial = readKeyMaterial();
        RSAPrivateKey key = parsePkcs8RsaPrivateKey(keyMaterial);
        requireStrongKey(key);
        return key;
    }

    /**
     * Validates every required value without touching key material.
     *
     * @throws IllegalStateException on the first absent or invalid value
     */
    public void validate() {
        if (!enabled) {
            throw new IllegalStateException("connect.signing.enabled must be true before the Connect handoff "
                    + "token signer can be activated");
        }
        if (!APPROVED_ALGORITHM.equals(algorithm)) {
            throw new IllegalStateException("connect.signing.algorithm must be exactly '" + APPROVED_ALGORITHM
                    + "'; a symmetric or alternative algorithm is not permitted");
        }
        if (keyPath == null || keyPath.isBlank()) {
            throw new IllegalStateException("connect.signing.key-path is required: the RSA private key must come "
                    + "from an external secret store or a mounted read-only key file");
        }
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalStateException("connect.signing.key-id is required and must be emitted in the JWT header");
        }
        String trimmedKeyId = keyId.strip();
        if (trimmedKeyId.length() > MAX_KEY_ID_LENGTH || !KEY_ID_PATTERN.matcher(trimmedKeyId).matches()) {
            throw new IllegalStateException("connect.signing.key-id must be 1-" + MAX_KEY_ID_LENGTH
                    + " characters of [A-Za-z0-9._:-] and must not contain whitespace or control characters");
        }
    }

    /**
     * Returns the configured key identifier as it is emitted in the token header.
     *
     * @return the stripped, validated key identifier
     */
    public String resolvedKeyId() {
        validate();
        return keyId.strip();
    }

    private byte[] readKeyMaterial() {
        Path path;
        try {
            path = Path.of(keyPath.strip());
        } catch (InvalidPathException ex) {
            throw new IllegalStateException("connect.signing.key-path is not a valid path", ex);
        }

        if (!Files.exists(path)) {
            throw new IllegalStateException("connect.signing.key-path does not exist at " + path);
        }
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("connect.signing.key-path must be a regular file at " + path);
        }
        if (!Files.isReadable(path)) {
            throw new IllegalStateException("connect.signing.key-path is not readable at " + path);
        }

        try {
            long size = Files.size(path);
            if (size == 0L) {
                throw new IllegalStateException("connect.signing.key-path is empty at " + path);
            }
            if (size > MAX_KEY_FILE_BYTES) {
                throw new IllegalStateException("connect.signing.key-path is larger than " + MAX_KEY_FILE_BYTES
                        + " bytes at " + path + " and is not a private key file");
            }
            return Files.readAllBytes(path);
        } catch (IOException ex) {
            // The cause is dropped deliberately: a reader error message can quote file content.
            throw new IllegalStateException("connect.signing.key-path could not be read at " + path);
        }
    }

    private RSAPrivateKey parsePkcs8RsaPrivateKey(byte[] material) {
        byte[] der = decodeKeyMaterial(material);

        try {
            var key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
            if (!(key instanceof RSAPrivateKey rsaPrivateKey)) {
                throw new IllegalStateException("the configured signing material is not an RSA private key");
            }
            return rsaPrivateKey;
        } catch (InvalidKeySpecException ex) {
            // Cause dropped: the message can quote input bytes.
            throw new IllegalStateException("the configured signing material is not a PKCS#8 RSA private key; "
                    + "convert the key with 'openssl pkcs8 -topk8 -nocrypt'");
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("the configured signing material is not a usable RSA private key");
        }
    }

    private byte[] decodeKeyMaterial(byte[] material) {
        String text = new String(material, StandardCharsets.US_ASCII);

        if (!text.contains(PEM_MARKER)) {
            // No PEM armour: treat the file as bare PKCS#8 DER.
            return material;
        }
        if (!text.contains(PEM_BEGIN) || !text.contains(PEM_END)) {
            // Armed, but not an unencrypted PKCS#8 private key (e.g. a certificate, an EC key, PKCS#1
            // "RSA PRIVATE KEY", or "ENCRYPTED PRIVATE KEY"). Refuse without echoing the header.
            throw new IllegalStateException("the configured signing material is not an unencrypted PKCS#8 RSA "
                    + "private key file; encrypted, certificate, EC and PKCS#1 forms are not accepted");
        }

        String body = text.substring(text.indexOf(PEM_BEGIN) + PEM_BEGIN.length(), text.indexOf(PEM_END));
        try {
            return Base64.getMimeDecoder().decode(body);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("the configured signing material is not valid base64 key material");
        }
    }

    private void requireStrongKey(RSAPrivateKey key) {
        int bits = key.getModulus().bitLength();
        if (bits < MIN_RSA_KEY_BITS) {
            throw new IllegalStateException("the configured RSA private key is " + bits
                    + " bits; at least " + MIN_RSA_KEY_BITS + " bits are required");
        }
    }
}
