package com.sellspark.SellsHRMS.notification.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class AesEncryptionUtilTest {

    private static final String KEY_A = "0123456789abcdef0123456789abcdef";
    private static final String KEY_B = "fedcba9876543210fedcba9876543210";

    private AesEncryptionUtil instance(String key) throws Exception {
        AesEncryptionUtil u = new AesEncryptionUtil();
        Field k = AesEncryptionUtil.class.getDeclaredField("encryptionKey");
        k.setAccessible(true);
        k.set(u, key);
        Field v = AesEncryptionUtil.class.getDeclaredField("encryptionVersion");
        v.setAccessible(true);
        v.set(u, 1);
        return u;
    }

    @Test
    void roundTripRecoversPlaintext() throws Exception {
        AesEncryptionUtil u = instance(KEY_A);
        String cipher = u.encrypt("smtp-secret-password");
        assertNotNull(cipher);
        assertEquals("smtp-secret-password", u.decrypt(cipher));
    }

    @Test
    void nullAndEmptyArePassedThrough() throws Exception {
        AesEncryptionUtil u = instance(KEY_A);
        assertNull(u.decrypt(null));
        assertEquals("", u.encrypt(""));
        assertEquals("", u.decrypt(""));
    }

    @Test
    void eachEncryptionUsesANewNonce() throws Exception {
        AesEncryptionUtil u = instance(KEY_A);
        String a = u.encrypt("same");
        String b = u.encrypt("same");
        assertNotEquals(a, b, "nonce reuse must be impossible");
        assertEquals("same", u.decrypt(a));
        assertEquals("same", u.decrypt(b));
    }

    @Test
    void encryptedValueCarriesVersionMetadata() throws Exception {
        AesEncryptionUtil u = instance(KEY_A);
        String cipher = u.encrypt("x");
        assertTrue(cipher.startsWith("1:"), "expected version prefix, got " + cipher);
    }

    @Test
    void tamperedCiphertextIsRejected() throws Exception {
        AesEncryptionUtil u = instance(KEY_A);
        String cipher = u.encrypt("hello");
        String[] parts = cipher.split(":", -1);
        byte[] raw = Base64.getDecoder().decode(parts[2]);
        raw[raw.length - 1] ^= (byte) 0xFF; // flip a byte in the embedded tag
        parts[2] = Base64.getEncoder().encodeToString(raw);
        String tampered = String.join(":", parts);
        assertNull(u.decrypt(tampered), "tampered ciphertext must not decrypt");
    }

    @Test
    void wrongKeyIsRejected() throws Exception {
        AesEncryptionUtil a = instance(KEY_A);
        AesEncryptionUtil b = instance(KEY_B);
        String cipher = a.encrypt("secret");
        assertNull(b.decrypt(cipher), "wrong key must not decrypt");
    }
}
