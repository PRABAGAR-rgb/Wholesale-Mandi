package com.freshbulk.service;

import com.freshbulk.entity.MfaRecoveryCode;
import com.freshbulk.entity.User;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.MfaRecoveryCodeRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Optional RFC-6238 TOTP Multi-Factor Authentication service for privileged accounts.
 * Never auto-enables MFA on existing users; encrypts secrets via AES-GCM and stores only SHA-256 hashes of recovery codes.
 */
@Service
@RequiredArgsConstructor
public class TotpMfaService {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int CODE_DIGITS = 6;
    private static final long STEP_SECONDS = 30L;

    private final UserRepository userRepository;
    private final MfaRecoveryCodeRepository recoveryCodeRepository;
    private final PayloadCryptoService cryptoService;
    private final SecurityAuditService securityAuditService;

    @Transactional(readOnly = true)
    public Map<String, Object> getStatus(Long userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        long remainingRecovery = recoveryCodeRepository.findByUserIdAndUsedAtIsNull(userId).size();
        return Map.of(
                "mfaEnabled", u.isMfaEnabled(),
                "enrolledAt", u.getMfaEnrolledAt() != null ? u.getMfaEnrolledAt().toString() : "",
                "remainingRecoveryCodes", remainingRecovery
        );
    }

    @Transactional
    public Map<String, Object> startEnrollment(Long userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (u.isMfaEnabled()) {
            throw new BadRequestException("TOTP MFA is already active on this account");
        }
        String rawSecret = generateBase32Secret(20);
        u.setMfaSecretEncrypted(cryptoService.encrypt(rawSecret));
        userRepository.save(u);

        String issuer = URLEncoder.encode("Arun Wholesale Mandi", StandardCharsets.UTF_8);
        String account = URLEncoder.encode(u.getEmail(), StandardCharsets.UTF_8);
        String otpAuthUri = "otpauth://totp/" + issuer + ":" + account + "?secret=" + rawSecret + "&issuer=" + issuer + "&digits=6&period=30";

        return Map.of(
                "secret", rawSecret,
                "otpAuthUri", otpAuthUri,
                "note", "Scan URI with an authenticator app and call /mfa/confirm with a live 6-digit code."
        );
    }

    @Transactional
    public Map<String, Object> confirmEnrollment(Long userId, String code, HttpServletRequest request) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (u.getMfaSecretEncrypted() == null) {
            throw new BadRequestException("MFA enrollment has not been initiated");
        }
        String secret = cryptoService.decrypt(u.getMfaSecretEncrypted());
        if (!verifyTotpCode(secret, code)) {
            throw new BadRequestException("Invalid authenticator verification code");
        }

        u.setMfaEnabled(true);
        u.setMfaEnrolledAt(Instant.now());
        userRepository.save(u);

        recoveryCodeRepository.deleteByUserId(userId);
        List<String> plaintextCodes = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String recovery = generateRecoveryCode();
            plaintextCodes.add(recovery);
            recoveryCodeRepository.save(MfaRecoveryCode.builder()
                    .user(u)
                    .codeHash(sha256Hex(recovery))
                    .build());
        }

        securityAuditService.recordEvent(u, SecurityEventType.MFA_ENABLED, SecurityEventStatus.SUCCESS,
                request, "Privileged account enabled TOTP MFA");

        return Map.of(
                "mfaEnabled", true,
                "recoveryCodes", plaintextCodes,
                "warning", "Save these single-use recovery codes safely. They will not be displayed again."
        );
    }

    @Transactional
    public boolean verifyChallenge(Long userId, String codeOrRecovery) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!u.isMfaEnabled() || u.getMfaSecretEncrypted() == null) {
            return true;
        }
        String trimmed = codeOrRecovery != null ? codeOrRecovery.trim().toUpperCase(Locale.ROOT) : "";
        String secret = cryptoService.decrypt(u.getMfaSecretEncrypted());
        if (verifyTotpCode(secret, trimmed)) {
            return true;
        }
        String candidateHash = sha256Hex(trimmed);
        for (MfaRecoveryCode rc : recoveryCodeRepository.findByUserIdAndUsedAtIsNull(userId)) {
            if (MessageDigest.isEqual(rc.getCodeHash().getBytes(StandardCharsets.UTF_8),
                    candidateHash.getBytes(StandardCharsets.UTF_8))) {
                rc.setUsedAt(Instant.now());
                recoveryCodeRepository.save(rc);
                return true;
            }
        }
        return false;
    }

    @Transactional
    public void disableMfa(Long userId, String codeOrRecovery, HttpServletRequest request) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!u.isMfaEnabled()) {
            return;
        }
        if (!verifyChallenge(userId, codeOrRecovery)) {
            throw new BadRequestException("Invalid MFA or recovery code required to disable MFA");
        }
        u.setMfaEnabled(false);
        u.setMfaSecretEncrypted(null);
        u.setMfaEnrolledAt(null);
        userRepository.save(u);
        recoveryCodeRepository.deleteByUserId(userId);
        securityAuditService.recordEvent(u, SecurityEventType.MFA_DISABLED, SecurityEventStatus.SUCCESS,
                request, "Privileged account disabled TOTP MFA");
    }

    public boolean verifyTotpCode(String base32Secret, String code) {
        if (code == null || !code.matches("^\\d{6}$")) {
            return false;
        }
        byte[] key = decodeBase32(base32Secret);
        long currentBucket = Instant.now().getEpochSecond() / STEP_SECONDS;
        for (long offset = -1; offset <= 1; offset++) {
            String expected = generateCodeForStep(key, currentBucket + offset);
            if (expected.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public String generateCodeForStep(byte[] key, long step) {
        try {
            byte[] data = ByteBuffer.allocate(8).putLong(step).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(data);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % (int) Math.pow(10, CODE_DIGITS);
            return String.format("%06d", otp);
        } catch (Exception ex) {
            throw new IllegalStateException("TOTP generation failed", ex);
        }
    }

    public static byte[] decodeBase32(String input) {
        String clean = input.trim().toUpperCase(Locale.ROOT).replace("=", "").replaceAll("\\s+", "");
        byte[] out = new byte[(clean.length() * 5) / 8];
        int buffer = 0;
        int bitsLeft = 0;
        int idx = 0;
        for (char c : clean.toCharArray()) {
            int val = BASE32_ALPHABET.indexOf(c);
            if (val < 0) continue;
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out[idx++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return out;
    }

    private String generateBase32Secret(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(BASE32_ALPHABET.charAt(RANDOM.nextInt(BASE32_ALPHABET.length())));
        }
        return sb.toString();
    }

    private String generateRecoveryCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
