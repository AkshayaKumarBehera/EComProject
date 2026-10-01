package com.fashion.commerce.user.api;

import java.util.UUID;

/** The one place the pricing dimensions of a customer are read from. */
public interface CustomerPricingDirectory {

    /**
     * @param customerId may be null, for a guest — answered with
     *        {@link CustomerPricingIdentity#anonymous()} rather than an empty
     *        Optional, because every caller would otherwise write the same
     *        null-check and one of them would eventually write it wrong.
     */
    CustomerPricingIdentity identityFor(UUID customerId);
}
