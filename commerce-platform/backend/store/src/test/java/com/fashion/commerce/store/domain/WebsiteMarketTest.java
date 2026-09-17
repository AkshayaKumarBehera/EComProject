package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebsiteMarketTest {

    @Test
    void nullable_values_represent_inheritance_and_explicit_values_are_normalized() {
        WebsiteMarket assignment = new WebsiteMarket(UUID.randomUUID(), UUID.randomUUID());
        assignment.configure(" inr ", "hi-IN");

        assertThat(assignment.getDefaultCurrency()).isEqualTo("INR");
        assertThat(assignment.getDefaultLanguage()).isEqualTo("hi-IN");

        assignment.configure("", null);
        assertThat(assignment.getDefaultCurrency()).isNull();
        assertThat(assignment.getDefaultLanguage()).isNull();
    }

    @Test
    void archived_assignment_is_terminal() {
        WebsiteMarket assignment = new WebsiteMarket(UUID.randomUUID(), UUID.randomUUID());
        assignment.changeStatus(WebsiteMarketStatus.ARCHIVED);

        assertThatThrownBy(() -> assignment.changeStatus(WebsiteMarketStatus.ACTIVE))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cannot be reopened");
    }
}
