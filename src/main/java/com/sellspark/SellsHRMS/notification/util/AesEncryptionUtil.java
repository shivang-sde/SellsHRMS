package com.sellspark.SellsHRMS.notification.util;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class AesEncryptionUtil {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 16; // 128 bits
    private static final int NONCE_LENGTH = 12; // Recommended for GCM

    @Value("${notification.encryption.key}")
    private String encryptionKey;

    @Value("${notification.encryption.version:1}")
    private int encryptionVersion;

    private SecretKeySpec getSecretKey() {
        byte[] keyBytes = encryptionKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length != 32) {
            log.warn("Encryption key should be 32 characters for AES-256");
        }
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }

    /**
     * Encrypt a plaintext value with AES-256-GCM.
     * Format: VERSION:BASE64(NONCE:BASE64(CIPHERTEXT)) 
     * The authentication tag is embedded by the Java GCM implementation.
     * This format enables versioning and nonce uniqueness.
     */
    public String encrypt(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            return plainText;
        }

        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            SecretKeySpec keySpec = getSecretKey();

            // Generate a random nonce (IV) for GCM
            byte[] nonce = new byte[NONCE_LENGTH];
            new java.security.SecureRandom().nextBytes(nonce);

            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, nonce);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);

            // Java AES/GCM/NoPadding: doFinal returns ciphertext with the 
            // authentication tag automatically appended.
            byte[] cipherTextWithTag = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            // Return: version:nonce_b64:ciphertext_b64 (tag embedded)
            String nonceB64 = Base64.getEncoder().encodeToString(nonce);
            String cipherTextB64 = Base64.getEncoder().encodeToString(cipherTextWithTag);

            return String.format("%d:%s:%s", encryptionVersion, nonceB64, cipherTextB64);
        } catch (Exception e) {
            log.error("Encryption failed", e);
            throw new RuntimeException("Encryption failed", e);
        }
    }

    /**
     * Decrypt a value encrypted with AesEncryptionUtil.
     * Supports multiple encryption versions for migration.
     */
    public String decrypt(String encryptedData) {
        if (encryptedData == null || encryptedData.isEmpty()) {
            return encryptedData;
        }

        try {
            // Parse format: version:nonce_b64:ciphertext_b64[:tag_b64]
            String[] parts = encryptedData.split(":", -1);
            if (parts.length < 3) {
                log.warn("Invalid encrypted data format: expected at least 3 parts, got {}", parts.length);
                // Try legacy ECB decryption as fallback
                return decryptLegacy(encryptedData);
            }

            int version = Integer.parseInt(parts[0]);
            String nonceB64 = parts[1];
            String cipherTextB64 = parts[2];

            byte[] nonce = Base64.getDecoder().decode(nonceB64);
            byte[] cipherText = Base64.getDecoder().decode(cipherTextB64);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            // Java AES/GCM/NoPadding: the tag is embedded in the ciphertext
            // returned by doFinal; use the 2-arg GCMParameterSpec constructor.
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, nonce);
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), gcmSpec);

            byte[] plainText = cipher.doFinal(cipherText);

            new String(plainText, StandardCharsets.UTF_8);
            return new String(plainText, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Decryption failed", e);
            // Try legacy ECB decryption as fallback for old records
            return decryptLegacy(encryptedData);
        }
    }

    /**
     * Legacy decryption for old ECB-encrypted records.
     * Detects version marker and attempts decryption.
     */
    private String decryptLegacy(String encryptedData) {
        try {
            // If it starts with a version marker like "1:" or higher, it's our new format
            // but decryption failed, so try to extract and try again
            if (encryptedData.contains(":")) {
                String[] parts = encryptedData.split(":", 2);
                String potentialVersion = parts[0];
                // If version is a number, it's our format; try with the remaining parts
                try {
                    int ver = Integer.parseInt(potentialVersion);
                    if (ver >= 1) {
                        // Try new format with just 3 parts missing
                        String remaining = encryptedData.substring(potentialVersion.length() + 1);
                        // Pad to 3 colon-separated parts
                        String[] remainingParts = remaining.split(":", -1);
                        if (remainingParts.length >= 3) {
                            // Reconstruct as version:nonce:ciphertext:tag
                            String reconstructed = String.format("%s:%s:%s:%s",
                                    potentialVersion, remainingParts[0], remainingParts[1], remainingParts[2]);
                            return decrypt(reconstructed);
                        }
                    }
                } catch (NumberFormatException nfe) {
                    // Not a version marker, it's legacy base64 encrypted data
                }
            }
            // Last resort: try as base64 encrypted with ECB
            byte[] decoded = Base64.getDecoder().decode(encryptedData);
            // Try AES ECB decryption
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, new javax.crypto.spec.SecretKeySpec(
                    encryptionKey.getBytes(java.nio.charset.StandardCharsets.UTF_8), "AES"));
            return new String(cipher.doFinal(decoded), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e2) {
            log.error("Legacy decryption also failed", e2);
            return null;
        }
    }
}