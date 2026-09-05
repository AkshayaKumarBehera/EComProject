package com.fashion.commerce.shared.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Currency;
import java.util.Locale;

import static org.assertj.core.api.Assertions.*;

class StoreContextHolderTest {

    @AfterEach
    void tearDown() { StoreContextHolder.clear(); }

    @Test
    void requires_a_bound_context() {
        // A missing store is the caller's mistake: 400 with a stable code, not a
        // 500. Asserting the contract rather than the wording, so improving the
        // message does not break the test.
        assertThatThrownBy(StoreContextHolder::require)
            .isInstanceOf(com.fashion.commerce.shared.error.BusinessException.class)
            .satisfies(e -> {
                var ex = (com.fashion.commerce.shared.error.BusinessException) e;
                org.assertj.core.api.Assertions.assertThat(ex.getCode()).isEqualTo("store.required");
                org.assertj.core.api.Assertions.assertThat(ex.getStatus().value()).isEqualTo(400);
            });
    }

    @Test
    void binds_and_clears() {
        StoreContextHolder.set(new StoreContext("flagship-in", Locale.of("en","IN"),
                                                Currency.getInstance("INR")));
        assertThat(StoreContextHolder.require().storeCode()).isEqualTo("flagship-in");
        StoreContextHolder.clear();
        assertThat(StoreContextHolder.find()).isEmpty();
    }

    @Test
    void rejects_blank_store_code() {
        assertThatThrownBy(() -> new StoreContext("  ", Locale.of("en","IN"),
                                                  Currency.getInstance("INR")))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
