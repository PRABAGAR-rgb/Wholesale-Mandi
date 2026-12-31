package com.freshbulk.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * BCrypt password encoder that safely pre-hashes inputs with SHA-256 + Base64 (44 ASCII bytes)
 * before applying BCrypt (work factor 12). This prevents BCrypt's 72-byte truncation limit on
 * long passphrases while maintaining full BCrypt salt and work-factor protection.
 */
public class Sha256PreHashingBCryptPasswordEncoder implements PasswordEncoder {

    private final BCryptPasswordEncoder delegate;

    public Sha256PreHashingBCryptPasswordEncoder() {
        this(12);
    }

    public Sha256PreHashingBCryptPasswordEncoder(int strength) {
        this.delegate = new BCryptPasswordEncoder(strength);
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("rawPassword cannot be null");
        }
        return delegate.encode(preHash(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        return delegate.matches(preHash(rawPassword), encodedPassword);
    }

    private String preHash(CharSequence rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] sha256 = digest.digest(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(sha256);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
