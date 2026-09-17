package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.MarketStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarketTest {

    @Test
    void normalizes_business_codes_and_optional_defaults() {
        Market market = new Market(" india ", " India ");
        market.update("India", "in", "inr", "hi-IN", "Asia/Kolkata");

        assertThat(market.getCode()).isEqualTo("INDIA");
        assertThat(market.getDefaultCountry()).isEqualTo("IN");
        assertThat(market.getDefaultCurrency()).isEqualTo("INR");
        assertThat(market.getDefaultLanguage()).isEqualTo("hi-IN");
    }

    @Test
    void archived_market_is_terminal() {
        Market market = new Market("INDIA", "India");
        market.changeStatus(MarketStatus.ARCHIVED);

        assertThatThrownBy(() -> market.changeStatus(MarketStatus.ACTIVE))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cannot be reopened");
    }

    @Test
    void draft_cannot_be_deactivated_or_reentered() {
        Market market = new Market("INDIA", "India");

        assertThatThrownBy(() -> market.changeStatus(MarketStatus.INACTIVE))
            .isInstanceOf(BusinessException.class);
        market.changeStatus(MarketStatus.ACTIVE);
        assertThatThrownBy(() -> market.changeStatus(MarketStatus.DRAFT))
            .isInstanceOf(BusinessException.class);
    }
}
