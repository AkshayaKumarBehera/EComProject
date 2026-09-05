package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.money.Money;
import java.math.BigDecimal;

public record TaxBreakdown(Money net, Money tax, Money gross, BigDecimal rate) {}
