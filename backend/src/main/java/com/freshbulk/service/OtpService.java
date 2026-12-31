package com.freshbulk.service;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.config.MailConfig;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Generates six-digit OTP challenges via SecureRandom and computes/verifies keyed HMAC-SHA256 digests.
 * OTP plaintext values are never logged or stored in persistent databases.
 */
@Service
public class OtpService {

    public static final String PURPOSE_EMAIL_VERIFICATION = "EMAIL_VERIFICATION";
    public static final String PURPOSE_PASSWORD_RESET = "PASSWORD_RESET";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final byte[] hmacKeyBytes;
    private final int otpLength;

    public OtpService(MailConfig mailConfig, JwtProperties jwtProperties) {
        this.otpLength = Math.max(6, Math.min(8, mailConfig.getOtpLength()));
        String rawSecret = StringUtils.hasText(mailConfig.getOtpSecret())
                ? mailConfig.getOtpSecret().trim()
                : deriveFallbackSecret(jwtProperties.getSecret(), "freshbulk-otp-hmac-key");
        this.hmacKeyBytes = rawSecret.getBytes(StandardCharsets.UTF_8);
    }

    public String generateNumericOtp() {
        int bound = (int) Math.pow(10, otpLength);
        int code = SECURE_RANDOM.nextInt(bound);
        return String.format(Locale.ROOT, "%0" + otpLength + "d", code);
    }

    public String computeOtpDigest(String purpose, String email, String otp) {
        if (!StringUtils.hasText(purpose) || !StringUtils.hasText(email) || !StringUtils.hasText(otp)) {
            throw new IllegalArgumentException("OTP digest inputs must not be blank");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String payload = purpose.trim() + ":" + normalizedEmail + ":" + otp.trim();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKeyBytes, "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute OTP HMAC digest", ex);
        }
    }

    public boolean matchesOtp(String purpose, String email, String candidateOtp, String storedDigest) {
        if (!StringUtils.hasText(candidateOtp) || !StringUtils.hasText(storedDigest)) {
            return false;
        }
        String candidateDigest = computeOtpDigest(purpose, email, candidateOtp);
        return MessageDigest.isEqual(
                candidateDigest.getBytes(StandardCharsets.UTF_8),
                storedDigest.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String deriveFallbackSecret(String baseSecret, String domain) {
        String source = StringUtils.hasText(baseSecret) ? baseSecret : "dev-fallback-key-change-me-immediately";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((domain + ":" + source).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
