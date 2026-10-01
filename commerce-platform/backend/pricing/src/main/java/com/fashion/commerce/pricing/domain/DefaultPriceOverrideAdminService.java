package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.persistence.PriceOverrideRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultPriceOverrideAdminService implements PriceOverrideAdminService {

    private final PriceOverrideRepository overrides;

    DefaultPriceOverrideAdminService(PriceOverrideRepository overrides) {
        this.overrides = overrides;
    }

    @Override @Transactional
    public UUID create(PriceOverrideCommand command, String actor) {
        return overrides.save(PriceOverride.create(validated(command), actor)).getId();
    }

    @Override @Transactional
    public OverrideView update(UUID id, long expectedVersion, PriceOverrideCommand command,
                               String actor) {
        PriceOverride override = require(id);
        requireVersion(override, expectedVersion);
        override.revise(validated(command), actor);
        return view(overrides.save(override));
    }

    @Override @Transactional
    public OverrideView changeStatus(UUID id, long expectedVersion, String status, String actor) {
        PriceOverride override = require(id);
        requireVersion(override, expectedVersion);
        override.changeStatus(status, actor);
        return view(overrides.save(override));
    }

    @Override @Transactional(readOnly = true)
    public OverrideView get(UUID id) { return view(require(id)); }

    @Override @Transactional(readOnly = true)
    public List<OverrideView> forParty(RuleScopeType scopeType, UUID partyId) {
        List<PriceOverride> found = switch (scopeType) {
            case CUSTOMER -> overrides.findByCustomerIdOrderByCreatedAtDesc(partyId);
            case ORGANIZATION -> overrides.findByOrganizationIdOrderByCreatedAtDesc(partyId);
            case CONTRACT -> overrides.findByContractIdOrderByCreatedAtDesc(partyId);
            default -> throw BusinessException.unprocessable("price_override.scope_unsupported",
                scopeType + " is not a party an override can be negotiated with");
        };
        return found.stream().map(this::view).toList();
    }

    @Override @Transactional(readOnly = true)
    public List<OverrideView> forSku(UUID skuId) {
        return overrides.findBySkuIdOrderByCreatedAtDesc(skuId).stream().map(this::view).toList();
    }

    private static PriceOverrideCommand validated(PriceOverrideCommand command) {
        try {
            command.validate();
            return command;
        } catch (IllegalArgumentException invalid) {
            throw BusinessException.unprocessable("price_override.invalid", invalid.getMessage());
        }
    }

    private PriceOverride require(UUID id) {
        return overrides.findById(id)
            .orElseThrow(() -> BusinessException.notFound("PriceOverride", id));
    }

    private static void requireVersion(PriceOverride override, long expectedVersion) {
        if (override.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("price_override.concurrent_update",
                "This override was changed by someone else — reload and reapply your changes");
        }
    }

    private OverrideView view(PriceOverride override) {
        return new OverrideView(override.getId(), override.getScopeType(), override.partyId(),
            override.getSkuId(), override.getCurrencyCode(), override.getFixedPrice(),
            override.getListPrice(), override.getMinQuantity(), override.getMaxQuantity(),
            override.getReason(), override.getPriority(), override.getValidFrom(),
            override.getValidTo(), override.getStatus(), override.getRowVersion());
    }
}
