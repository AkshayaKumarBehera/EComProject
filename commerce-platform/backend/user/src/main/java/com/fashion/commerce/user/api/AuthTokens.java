package com.fashion.commerce.user.api;

import java.util.UUID;

/**
 * What a successful authentication returns.
 *
 * <p>The refresh token is returned in plaintext exactly once, here. Only its
 * hash is stored, so it cannot be recovered later — losing it means logging in
 * again, which is the correct trade.
 */
public record AuthTokens(UUID customerId, String accessToken, long expiresInSeconds,
                         String refreshToken) {}
