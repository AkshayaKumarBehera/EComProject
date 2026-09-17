package com.fashion.commerce.crmloyalty.api;

import java.util.Set;
import java.util.UUID;

/** Contract-only placeholder; persistence and segmentation rules are intentionally undecided. */
public record CustomerEngagementProfile(UUID customerId, Set<String> segments, Set<String> preferences) {}
