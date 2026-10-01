package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteDomainService;
import com.fashion.commerce.store.persistence.WebsiteDomainRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultWebsiteDomainService implements WebsiteDomainService {

    private final WebsiteDomainRepository domains;
    private final WebsiteRepository websites;

    DefaultWebsiteDomainService(WebsiteDomainRepository domains, WebsiteRepository websites) {
        this.domains = domains;
        this.websites = websites;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DomainView> list(UUID websiteId) {
        return domains.findByWebsiteIdOrderByCreatedAtAsc(websiteId).stream().map(this::toView).toList();
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public DomainView add(UUID websiteId, String domain) {
        Website website = requireWebsite(websiteId);
        if (domains.existsByDomain(domain)) {
            throw BusinessException.conflict("website.domain_exists",
                "A website with domain " + domain + " already exists");
        }
        WebsiteDomain entry = new WebsiteDomain(websiteId, domain);
        // The very first domain a website ever gets is necessarily its primary —
        // there is nothing yet to demote, and leaving a website with zero
        // primary domains is a state nothing else in this service can recover
        // from cleanly.
        if (domains.countByWebsiteId(websiteId) == 0) {
            entry.makePrimary();
            website.setDomain(domain);
        }
        return toView(domains.save(entry));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void remove(UUID websiteId, UUID domainId) {
        WebsiteDomain entry = require(websiteId, domainId);
        if (entry.isPrimary()) {
            throw BusinessException.unprocessable("website.domain_is_primary",
                "Promote another domain to primary before removing this one");
        }
        if (domains.countByWebsiteId(websiteId) <= 1) {
            throw BusinessException.unprocessable("website.domain_required",
                "A website must always have at least one domain");
        }
        domains.delete(entry);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public DomainView setPrimary(UUID websiteId, UUID domainId) {
        Website website = requireWebsite(websiteId);
        WebsiteDomain target = require(websiteId, domainId);
        // Flushed as its own statement, ahead of the promotion below: the
        // partial unique index on (website_id) WHERE is_primary is not
        // deferrable (Postgres has no deferrable partial unique constraint),
        // so both rows briefly holding is_primary=true in the same flush
        // batch — plausible, since target was loaded into the persistence
        // context before this one — would violate it.
        domains.findByWebsiteIdAndPrimaryTrue(websiteId)
            .filter(current -> !current.getId().equals(domainId))
            .ifPresent(current -> {
                current.clearPrimary();
                domains.saveAndFlush(current);
            });
        target.makePrimary();
        website.setDomain(target.getDomain());
        return toView(target);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public DomainView verify(UUID websiteId, UUID domainId) {
        WebsiteDomain entry = require(websiteId, domainId);
        entry.verify();
        return toView(entry);
    }

    private WebsiteDomain require(UUID websiteId, UUID domainId) {
        WebsiteDomain entry = domains.findById(domainId)
            .orElseThrow(() -> BusinessException.notFound("Domain", domainId.toString()));
        if (!entry.getWebsiteId().equals(websiteId)) {
            throw BusinessException.notFound("Domain", domainId.toString());
        }
        return entry;
    }

    private Website requireWebsite(UUID websiteId) {
        return websites.findById(websiteId)
            .orElseThrow(() -> BusinessException.notFound("Website", websiteId.toString()));
    }

    private DomainView toView(WebsiteDomain d) {
        return new DomainView(d.getId(), d.getWebsiteId(), d.getDomain(), d.isPrimary(),
            d.isVerified(), d.getVerifiedAt(), d.getCreatedAt());
    }
}
