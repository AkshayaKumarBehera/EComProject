package com.fashion.commerce.user.api;

import java.util.Set;
import java.util.UUID;

/** Who the operator is and what they are allowed to do. Never carries the hash. */
public record StaffProfile(UUID id, String email, String displayName,
                           String status, Set<String> roles) {}
