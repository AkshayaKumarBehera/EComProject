package com.fashion.commerce.user.api;

import java.util.UUID;

public record CustomerProfile(UUID id, String email, String phone,
                              String firstName, String lastName,
                              boolean phoneVerified, boolean emailVerified,
                              boolean hasPassword, String preferredLocale) {}
