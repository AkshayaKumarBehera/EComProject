package com.fashion.commerce.store.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Manages the set of domains bound to a {@link WebsiteAdminService.WebsiteView}.
 * A website has exactly one primary domain at any time (mirrored onto
 * {@code website.domain} for every existing check that already reads that
 * column) and any number of additional, non-primary domains — e.g. a legacy
 * hostname kept alive during a migration, or a market-specific alias.
 */
public interface WebsiteDomainService {

    record DomainView(UUID id, UUID websiteId, String domain, boolean primary,
                      boolean verified, Instant verifiedAt, Instant createdAt) {}

    List<DomainView> list(UUID websiteId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code website.domain_exists}) if another website already owns
     *         this domain.
     */
    DomainView add(UUID websiteId, String domain);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 422 if this
     *         is the website's only domain, or its current primary — a
     *         website can never be left without a primary domain, and
     *         removing the primary without first promoting another would do
     *         exactly that.
     */
    void remove(UUID websiteId, UUID domainId);

    /**
     * Promotes {@code domainId} to primary, demoting whichever domain held
     * that position, and mirrors the new primary onto {@code website.domain}
     * in the same transaction.
     */
    DomainView setPrimary(UUID websiteId, UUID domainId);

    DomainView verify(UUID websiteId, UUID domainId);
}
