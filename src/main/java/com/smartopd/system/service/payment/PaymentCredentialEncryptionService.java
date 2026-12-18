
package com.smartopd.system.service.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class PaymentCredentialEncryptionService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH = 128;
    private static final int KEY_LENGTH = 32;

    private final SecretKeySpec secretKey;
    private final SecureRandom secureRandom;

    public PaymentCredentialEncryptionService(
            @Value("${smartopd.payment.encryption-key:}") String encodedKey) {

        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException(
                    "Payment encryption key is not configured."
            );
        }

        try {
            byte[] keyBytes = Base64.getDecoder().decode(encodedKey);

            if (keyBytes.length != KEY_LENGTH) {
                throw new IllegalStateException(
                        "Payment encryption key must be exactly 32 bytes."
                );
            }

            this.secretKey = new SecretKeySpec(keyBytes, "AES");
            this.secureRandom = new SecureRandom();

        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Payment encryption key must be valid Base64.",
                    exception
            );
        }
    }

    public String encrypt(String plainText) {

        if (plainText == null || plainText.isBlank()) {
            throw new IllegalArgumentException(
                    "Cannot encrypt an empty credential."
            );
        }

        try {
            byte[] nonce = new byte[NONCE_LENGTH];
            secureRandom.nextBytes(nonce);

            Cipher cipher = Cipher.getInstance(ALGORITHM);

            GCMParameterSpec parameterSpec =
                    new GCMParameterSpec(TAG_LENGTH, nonce);

            cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);

            byte[] encryptedData =
                    cipher.doFinal(plainText.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            byte[] combined = new byte[nonce.length + encryptedData.length];

            System.arraycopy(nonce, 0, combined, 0, nonce.length);

            System.arraycopy(
                    encryptedData,
                    0,
                    combined,
                    nonce.length,
                    encryptedData.length
            );

            return Base64.getEncoder().encodeToString(combined);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to encrypt payment credential.",
                    exception
            );
        }
    }

    public String decrypt(String encryptedText) {

        if (encryptedText == null || encryptedText.isBlank()) {
            throw new IllegalArgumentException(
                    "Encrypted credential is required."
            );
        }

        try {
            byte[] combined = Base64.getDecoder().decode(encryptedText);

            if (combined.length <= NONCE_LENGTH) {
                throw new IllegalArgumentException(
                        "Invalid encrypted credential."
                );
            }

            byte[] nonce = new byte[NONCE_LENGTH];

            byte[] encryptedData =
                    new byte[combined.length - NONCE_LENGTH];

            System.arraycopy(
                    combined, 0, nonce, 0, NONCE_LENGTH
            );

            System.arraycopy(
                    combined,
                    NONCE_LENGTH,
                    encryptedData,
                    0,
                    encryptedData.length
            );

            Cipher cipher = Cipher.getInstance(ALGORITHM);

            GCMParameterSpec parameterSpec =
                    new GCMParameterSpec(TAG_LENGTH, nonce);

            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

            byte[] decryptedData = cipher.doFinal(encryptedData);

            return new String(
                    decryptedData,
                    java.nio.charset.StandardCharsets.UTF_8
            );

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to decrypt payment credential. Check the encryption key.",
                    exception
            );
        }
    }
}
