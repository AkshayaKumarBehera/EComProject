package com.fashion.commerce.media.domain;

import java.util.UUID;

/** Outbox payload for {@code MediaVariantGenerationHandler}'s event type of the same name. */
record MediaVariantGenerationRequested(UUID mediaId) {}
