package com.fashion.commerce.user.domain;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Generation and hashing of secrets, kept in one place so the choices are
 * visible together rather than scattered across services.
 *
 * <p>Two different hashes on purpose. A six-digit OTP has around twenty bits of
 * entropy, so it is hashed with BCrypt: slow enough that a leaked table cannot
 * be reversed by brute force. A refresh token is 256 bits of random, so a fast
 * SHA-256 is appropriate and BCrypt would only add latency to every refresh.
 * Using one algorithm for both would be wrong in one direction or the other.
 */
@Component
public class OneTimeCodes {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PasswordEncoder encoder;

    public OneTimeCodes(PasswordEncoder encoder) { this.encoder = encoder; }

    /** Six digits, uniformly distributed, leading zeros preserved. */
    public String newOtp() {
        return "%06d".formatted(RANDOM.nextInt(1_000_000));
    }

    /** 256 bits, URL-safe. Long enough that guessing is not a threat model. */
    public String newOpaqueToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashOtp(String otp) { return encoder.encode(otp); }

    /** Constant-time via BCrypt's own comparison. */
    public boolean otpMatches(String otp, String hash) { return encoder.matches(otp, hash); }

    public String hashOpaqueToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required and must be present", e);
        }
    }
}
