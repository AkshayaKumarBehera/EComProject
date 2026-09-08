package com.fashion.commerce.media.api;

import java.util.UUID;

/** One asset attached to one target, in gallery order. */
public record MediaAssignmentView(
    UUID assignmentId,
    MediaAssetView asset,
    TargetType targetType,
    UUID targetId,
    UUID variantId,
    String usage,
    int position,
    boolean primary
) {}
