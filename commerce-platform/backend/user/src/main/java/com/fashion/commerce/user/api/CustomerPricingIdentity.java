package com.fashion.commerce.user.api;

import java.util.Set;
import java.util.UUID;

/**
 * Who a customer is, for the purpose of deciding what they pay.
 *
 * <p>Every field here is read from the authenticated customer and none of it is
 * ever accepted from a request. A storefront that could name an organization
 * could name somebody else's and buy at a contract it never signed, so this
 * record exists partly to make that boundary a type rather than a convention.
 *
 * @param organizationAncestorIds the organizations above this customer's own,
 *        which is what an ORGANIZATION_GROUP pricing rule names. The hierarchy
 *        already existed; adding a second grouping table would have given the
 *        same relationship two places to be true and one place to drift.
 */
public record CustomerPricingIdentity(
    UUID customerId,
    UUID organizationId,
    Set<UUID> organizationAncestorIds,
    Set<UUID> customerSegmentIds
) {
    public CustomerPricingIdentity {
        organizationAncestorIds = organizationAncestorIds == null
            ? Set.of() : Set.copyOf(organizationAncestorIds);
        customerSegmentIds = customerSegmentIds == null ? Set.of() : Set.copyOf(customerSegmentIds);
    }

    /** A guest: no organization, no groups, nothing negotiated. */
    public static CustomerPricingIdentity anonymous() {
        return new CustomerPricingIdentity(null, null, Set.of(), Set.of());
    }

    public boolean isBusinessBuyer() { return organizationId != null; }
}
