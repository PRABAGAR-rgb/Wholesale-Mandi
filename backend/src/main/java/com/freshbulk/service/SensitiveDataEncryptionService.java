package com.freshbulk.service;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.config.KycProperties;
import com.freshbulk.exception.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Provides AES-256-GCM encryption for sensitive KYC numbers and stored private documents,
 * alongside strict format validation and masking helpers so full PII is never exposed in logs or ordinary views.
 */
@Service
public class SensitiveDataEncryptionService {

    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");
    private static final Pattern LAST4_PATTERN = Pattern.compile("^\\d{4}$");

    private final SecretKey secretKey;

    public SensitiveDataEncryptionService(KycProperties kycProperties, JwtProperties jwtProperties) {
        String seed = StringUtils.hasText(kycProperties.getEncryptionKey())
                ? kycProperties.getEncryptionKey().trim()
                : "freshbulk-kyc-aes:" + (StringUtils.hasText(jwtProperties.getSecret())
                        ? jwtProperties.getSecret().trim()
                        : "dev-kyc-fallback-change-me");
        this.secretKey = new SecretKeySpec(sha256(seed), "AES");
    }

    public String encryptString(String plaintext) {
        if (!StringUtils.hasText(plaintext)) {
            return null;
        }
        byte[] cipherBytes = encryptBytes(plaintext.trim().getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(cipherBytes);
    }

    public String decryptString(String ciphertextBase64) {
        if (!StringUtils.hasText(ciphertextBase64)) {
            return null;
        }
        byte[] plainBytes = decryptBytes(Base64.getDecoder().decode(ciphertextBase64));
        return new String(plainBytes, StandardCharsets.UTF_8);
    }

    public byte[] encryptBytes(byte[] plaintext) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext);
            byte[] combined = new byte[IV_LENGTH + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
            System.arraycopy(encrypted, 0, combined, IV_LENGTH, encrypted.length);
            return combined;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encrypt confidential KYC data", ex);
        }
    }

    public byte[] decryptBytes(byte[] combined) {
        try {
            if (combined == null || combined.length <= IV_LENGTH) {
                throw new IllegalArgumentException("Corrupt encrypted KYC payload");
            }
            byte[] iv = new byte[IV_LENGTH];
            byte[] ciphertext = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            System.arraycopy(combined, IV_LENGTH, ciphertext, 0, ciphertext.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(ciphertext);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to decrypt confidential KYC data", ex);
        }
    }

    /**
     * Validates only the last four digits of Aadhaar and returns standard masked format (XXXX XXXX 1234).
     * Never stores or accepts the complete 12-digit Aadhaar number by default.
     */
    public String formatAndValidateAadhaarLast4(String rawInput) {
        if (!StringUtils.hasText(rawInput)) {
            throw new BadRequestException("Last 4 digits of Aadhaar are required.");
        }
        String digits = rawInput.replaceAll("[\\s\\-X*x]", "").trim();
        if (!LAST4_PATTERN.matcher(digits).matches()) {
            throw new BadRequestException("Provide only the last 4 numeric digits of your masked Aadhaar.");
        }
        return "XXXX XXXX " + digits;
    }

    /**
     * Normalizes lowercase PAN to uppercase and validates against ^[A-Z]{5}[0-9]{4}[A-Z]$.
     * Note: Format validation is syntactic only and does not represent NSDL/Income Tax verification.
     */
    public String normalizeAndValidatePan(String rawPan) {
        if (!StringUtils.hasText(rawPan)) {
            throw new BadRequestException("PAN number is required.");
        }
        String normalized = rawPan.trim().toUpperCase(Locale.ROOT);
        if (!PAN_PATTERN.matcher(normalized).matches()) {
            throw new BadRequestException("PAN number must match format AAAAA9999A (e.g., ABCDE1234F).");
        }
        return normalized;
    }

    public String maskPan(String normalizedPan) {
        if (!StringUtils.hasText(normalizedPan) || normalizedPan.length() != 10) {
            return "XXXXX****X";
        }
        return normalizedPan.substring(0, 2) + "***" + normalizedPan.substring(5, 9) + normalizedPan.charAt(9);
    }

    public String maskIdentifier(String rawNumber) {
        if (!StringUtils.hasText(rawNumber)) {
            return "****";
        }
        String cleaned = rawNumber.trim().toUpperCase(Locale.ROOT);
        if (cleaned.length() <= 4) {
            return "****" + cleaned;
        }
        int maskedLen = Math.min(cleaned.length() - 4, 8);
        return "*".repeat(maskedLen) + cleaned.substring(cleaned.length() - 4);
    }

    private static byte[] sha256(String input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
