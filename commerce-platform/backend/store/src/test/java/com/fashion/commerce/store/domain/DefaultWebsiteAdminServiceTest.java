package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteAdminService.CreateCommand;
import com.fashion.commerce.store.api.WebsiteAdminService.UpdateCommand;
import com.fashion.commerce.store.api.WebsiteStatus;
import com.fashion.commerce.store.persistence.StoreRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DefaultWebsiteAdminServiceTest {

    private WebsiteRepository websites;
    private StoreRepository stores;
    private DefaultWebsiteAdminService service;
    private Store store;

    @BeforeEach
    void setUp() {
        websites = mock(WebsiteRepository.class);
        stores = mock(StoreRepository.class);
        // jdbc is only touched by assignChannel, which this class does not cover;
        // a mock keeps the constructor honest without pretending otherwise.
        service = new DefaultWebsiteAdminService(websites, stores,
            mock(org.springframework.jdbc.core.JdbcTemplate.class));

        store = new Store("IN-WEB", "Kalā India", "hi-IN", "INR");
        when(stores.findById(any())).thenReturn(Optional.of(store));
        when(websites.save(any(Website.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private CreateCommand validCommand() {
        return new CreateCommand("in-web-site", "Kalā Storefront", "STOREFRONT",
            "kala.example.com", "https://kala.example.com", null, "hi-IN", "INR", "IN", null, null,
            null, null, null, null, null, null, null, true, true, true);
    }

    @Test
    void rejects_a_duplicate_code() {
        when(websites.existsByCode("in-web-site")).thenReturn(true);

        assertThatThrownBy(() -> service.create(UUID.randomUUID(), validCommand()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already exists");
    }

    @Test
    void rejects_a_duplicate_domain() {
        when(websites.existsByDomain("kala.example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(UUID.randomUUID(), validCommand()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already exists");
    }

    @Test
    void creates_a_website_with_the_given_fields() {
        var view = service.create(UUID.randomUUID(), validCommand());

        assertThat(view.code()).isEqualTo("in-web-site");
        assertThat(view.domain()).isEqualTo("kala.example.com");
        assertThat(view.status()).isEqualTo(WebsiteStatus.DRAFT);
        assertThat(view.storeCode()).isEqualTo("IN-WEB");
    }

    @Test
    void update_rejects_a_stale_expected_version() {
        Website website = new Website(UUID.randomUUID(), "in-web-site", "Kalā Storefront",
            "kala.example.com", "https://kala.example.com", "hi-IN", "INR", "IN");
        UUID id = UUID.randomUUID();
        when(websites.findById(id)).thenReturn(Optional.of(website));

        UpdateCommand command = new UpdateCommand(5, "New name", null, "kala.example.com",
            "https://kala.example.com", null, "hi-IN", "INR", "IN", null, null, null, null, null, null,
            null, null, null, true, true, true);

        assertThatThrownBy(() -> service.update(id, command))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");
    }

    @Test
    void activation_is_refused_without_a_domain() {
        Website website = new Website(UUID.randomUUID(), "in-web-site", "Kalā Storefront",
            "", "https://kala.example.com", "hi-IN", "INR", "IN");
        UUID id = UUID.randomUUID();
        when(websites.findById(id)).thenReturn(Optional.of(website));

        assertThatThrownBy(() -> service.changeStatus(id, WebsiteStatus.ACTIVE))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Domain is required");
    }

    @Test
    void activation_succeeds_once_domain_baseurl_locale_and_currency_are_present() {
        Website website = new Website(UUID.randomUUID(), "in-web-site", "Kalā Storefront",
            "kala.example.com", "https://kala.example.com", "hi-IN", "INR", "IN");
        UUID id = UUID.randomUUID();
        when(websites.findById(id)).thenReturn(Optional.of(website));

        var view = service.changeStatus(id, WebsiteStatus.ACTIVE);

        assertThat(view.status()).isEqualTo(WebsiteStatus.ACTIVE);
    }
}
