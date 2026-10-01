package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.persistence.PriceListRepository;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

@Service
class DefaultFxPriceGenerationService implements FxPriceGenerationService {
    private final PriceRowRepository entries;
    private final PriceListRepository lists;
    private final ExchangeRateProvider rates;
    private final PriceRoundingService rounding;

    DefaultFxPriceGenerationService(PriceRowRepository entries, PriceListRepository lists,
                                    ExchangeRateProvider rates, PriceRoundingService rounding) {
        this.entries = entries;
        this.lists = lists;
        this.rates = rates;
        this.rounding = rounding;
    }

    @Override @Transactional(readOnly = true)
    public Preview preview(UUID sourcePriceEntryId, UUID targetPriceListId, Instant at) {
        Instant instant = at == null ? Instant.now() : at;
        PriceRow source = requireEntry(sourcePriceEntryId);
        PriceList target = requireList(targetPriceListId);
        ExchangeRate rate = rates.getRate(source.getCurrency(), target.getCurrency(), instant);
        BigDecimal raw = source.getAmount().multiply(rate.rate());
        PriceRoundingService.RoundedPrice rounded = rounding.round(raw, target.getCurrency(), target.getMarketId());
        PriceRow existing = existingFor(source, target, instant);
        boolean protectedManual = existing != null
            && (existing.getPriceSource() != PriceSource.FX_DERIVED || existing.isMerchantOverride());
        return new Preview(source.getId(), target.getId(), source.getCurrency(), target.getCurrency(),
            rate.id(), rate.rate(), source.getAmount(), raw, rounded.currencyRounded(),
            rounded.commerciallyRounded(), rounded.ruleCode(),
            existing == null ? null : existing.getAmount(),
            existing == null ? null : existing.getPriceSource(), protectedManual);
    }

    @Override @Transactional
    public UUID generate(UUID sourcePriceEntryId, UUID targetPriceListId, Instant at,
                         boolean replaceExistingFxDerived) {
        Instant instant = at == null ? Instant.now() : at;
        PriceRow source = requireEntry(sourcePriceEntryId);
        PriceList target = requireList(targetPriceListId);
        Preview preview = preview(sourcePriceEntryId, targetPriceListId, instant);
        PriceRow existing = existingFor(source, target, instant);
        if (existing != null) {
            if (existing.getPriceSource() != PriceSource.FX_DERIVED || existing.isMerchantOverride()) {
                throw BusinessException.conflict("fx.manual_price_protected",
                    "An existing manual or merchant-overridden price will not be replaced by FX generation");
            }
            if (!replaceExistingFxDerived) {
                throw BusinessException.conflict("fx.price_exists",
                    "An FX-derived price already exists; explicitly select regeneration");
            }
            // Superseded by regeneration, not by a person.
            existing.withdraw(instant, "fx-generation");
        }

        PriceRow generated = sameTarget(source, target, preview.suggestedPrice())
            .minQty(source.getMinQty()).maxQty(source.getMaxQty())
            .source(PriceSource.FX_DERIVED, source.getId(), preview.fxRateId(), preview.fxRate(),
                preview.rawConvertedPrice(), false)
            .window(instant, null);
        if (source.getMrp() != null) {
            BigDecimal convertedMrp = source.getMrp().multiply(preview.fxRate());
            generated.mrp(rounding.round(convertedMrp, target.getCurrency(), target.getMarketId())
                .commerciallyRounded());
        }
        return entries.save(generated).getId();
    }

    private PriceRow sameTarget(PriceRow source, PriceList target, BigDecimal amount) {
        PriceRow generated;
        if (source.getVariantId() != null) {
            generated = PriceRow.forVariant(source.getVariantId(), target.getCurrency(), amount);
        } else if (source.getProductId() != null) {
            generated = PriceRow.forProduct(source.getProductId(), target.getCurrency(), amount);
        } else {
            generated = PriceRow.forPriceGroup(source.getPriceGroupId(), target.getCurrency(), amount);
        }
        return generated.inList(target);
    }

    private PriceRow existingFor(PriceRow source, PriceList target, Instant at) {
        return entries.findByPriceListIdOrderByCreatedAtDesc(target.getId()).stream()
            .filter(candidate -> sameTarget(candidate, source))
            .filter(candidate -> candidate.getMinQty() == source.getMinQty())
            .filter(candidate -> Objects.equals(candidate.getMaxQty(), source.getMaxQty()))
            // Draft lists also contain authored prices. List publication must
            // never determine whether an existing manual entry is protected.
            .filter(candidate -> candidate.getValidTo() == null || candidate.getValidTo().isAfter(at))
            .max(Comparator.comparing(PriceRow::getCreatedAt)).orElse(null);
    }

    private boolean sameTarget(PriceRow left, PriceRow right) {
        return Objects.equals(left.getVariantId(), right.getVariantId())
            && Objects.equals(left.getProductId(), right.getProductId())
            && Objects.equals(left.getPriceGroupId(), right.getPriceGroupId());
    }

    private PriceRow requireEntry(UUID id) {
        return entries.findById(id).orElseThrow(() -> BusinessException.notFound("PriceEntry", id));
    }

    private PriceList requireList(UUID id) {
        return lists.findById(id).orElseThrow(() -> BusinessException.notFound("PriceList", id));
    }
}
