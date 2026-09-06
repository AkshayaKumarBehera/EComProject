package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.TaxAdminService;
import com.fashion.commerce.pricing.persistence.TaxClassRepository;
import com.fashion.commerce.pricing.persistence.TaxRateRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Service
class DefaultTaxAdminService implements TaxAdminService {

    private final TaxClassRepository classes;
    private final TaxRateRepository rates;

    DefaultTaxAdminService(TaxClassRepository classes, TaxRateRepository rates) {
        this.classes = classes;
        this.rates = rates;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaxClassView> listClasses() {
        return classes.findAll().stream()
            .sorted(Comparator.comparing(TaxClass::getCode))
            .map(this::toView)
            .toList();
    }

    @Override
    @Transactional
    public TaxClassView createClass(String code, String name, String hsnCode) {
        classes.findByCode(code).ifPresent(c -> {
            throw BusinessException.conflict("tax_class.exists", "Tax class " + code + " already exists");
        });
        return toView(classes.save(new TaxClass(code, name, hsnCode)));
    }

    @Override
    @Transactional
    public void renameClass(String code, String name, String hsnCode) {
        requireClass(code).rename(name, hsnCode);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaxRateView> ratesFor(String taxClassCode) {
        TaxClass taxClass = requireClass(taxClassCode);
        return rates.findByTaxClassIdOrderByValidFromDesc(taxClass.getId()).stream()
            .map(this::toView)
            .toList();
    }

    @Override
    @Transactional
    public TaxRateView addRate(String taxClassCode, String country, String region, BigDecimal rate,
                               BigDecimal minItemValue, Instant validFrom, Instant validTo) {
        TaxClass taxClass = requireClass(taxClassCode);
        TaxRate saved = rates.save(new TaxRate(taxClass.getId(), country, region, rate,
            minItemValue, validFrom == null ? Instant.now() : validFrom, validTo));
        return toView(saved);
    }

    private TaxClass requireClass(String code) {
        return classes.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("TaxClass", code));
    }

    private TaxClassView toView(TaxClass c) {
        return new TaxClassView(c.getId(), c.getCode(), c.getName(), c.getHsnCode());
    }

    private TaxRateView toView(TaxRate r) {
        return new TaxRateView(r.getId(), r.getTaxClassId(), r.getCountry(), r.getRegion(),
            r.getRate(), r.getMinItemValue(), r.getValidFrom(), r.getValidTo());
    }
}
