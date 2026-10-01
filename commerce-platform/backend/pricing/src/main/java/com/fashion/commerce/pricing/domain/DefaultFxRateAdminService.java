package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.ExchangeRate;
import com.fashion.commerce.pricing.api.FxRateAdminService;
import com.fashion.commerce.pricing.persistence.FxRateRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultFxRateAdminService implements FxRateAdminService {
    private final FxRateRepository rates;

    DefaultFxRateAdminService(FxRateRepository rates) { this.rates = rates; }

    @Override @Transactional
    public FxRateView create(FxRateCommand command) {
        FxRate rate = FxRate.create(command.baseCurrency(), command.targetCurrency(), command.rate(),
            command.provider(), command.rateTimestamp(), command.validFrom(), command.validTo());
        return view(rates.save(rate));
    }

    @Override @Transactional
    public FxRateView changeStatus(UUID id, long expectedVersion, String status) {
        FxRate rate = require(id);
        if (rate.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("fx.concurrent_update",
                "The FX rate was changed by another user; reload it before saving");
        }
        rate.changeStatus(status);
        rates.flush();
        return view(rate);
    }

    @Override @Transactional(readOnly = true)
    public List<FxRateView> list() { return rates.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList(); }

    private FxRate require(UUID id) {
        return rates.findById(id).orElseThrow(() -> BusinessException.notFound("FxRate", id));
    }

    private FxRateView view(FxRate rate) {
        ExchangeRate v = rate.view();
        return new FxRateView(v.id(), v.baseCurrency(), v.targetCurrency(), v.rate(), v.provider(),
            v.rateTimestamp(), v.validFrom(), v.validTo(), rate.getStatus(), rate.getRowVersion());
    }
}
