package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.persistence.WebsiteDomainRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DefaultWebsiteDomainServiceTest {

    private WebsiteDomainRepository domains;
    private WebsiteRepository websites;
    private DefaultWebsiteDomainService service;
    private Website website;
    private UUID websiteId;

    @BeforeEach
    void setUp() {
        domains = mock(WebsiteDomainRepository.class);
        websites = mock(WebsiteRepository.class);
        service = new DefaultWebsiteDomainService(domains, websites);

        websiteId = UUID.randomUUID();
        website = new Website(UUID.randomUUID(), "in-web-site", "Kalā Storefront",
            "kala.example.com", "https://kala.example.com", "hi-IN", "INR", "IN");
        when(websites.findById(websiteId)).thenReturn(Optional.of(website));
        when(domains.save(any(WebsiteDomain.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void the_first_domain_added_becomes_primary_and_mirrors_onto_the_website() {
        when(domains.countByWebsiteId(websiteId)).thenReturn(0L);

        var view = service.add(websiteId, "kala.example.com");

        assertThat(view.primary()).isTrue();
        assertThat(website.getDomain()).isEqualTo("kala.example.com");
    }

    @Test
    void a_second_domain_is_not_primary() {
        when(domains.countByWebsiteId(websiteId)).thenReturn(1L);

        var view = service.add(websiteId, "kala-alt.example.com");

        assertThat(view.primary()).isFalse();
    }

    @Test
    void rejects_a_domain_already_owned_elsewhere() {
        when(domains.existsByDomain("taken.example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.add(websiteId, "taken.example.com"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already exists");
    }

    @Test
    void refuses_to_remove_the_primary_domain() {
        WebsiteDomain primary = new WebsiteDomain(websiteId, "kala.example.com");
        primary.makePrimary();
        UUID domainId = UUID.randomUUID();
        when(domains.findById(domainId)).thenReturn(Optional.of(withId(primary, domainId)));

        assertThatThrownBy(() -> service.remove(websiteId, domainId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Promote another domain");
    }

    @Test
    void refuses_to_remove_a_websites_only_domain() {
        WebsiteDomain only = new WebsiteDomain(websiteId, "kala-alt.example.com");
        UUID domainId = UUID.randomUUID();
        when(domains.findById(domainId)).thenReturn(Optional.of(withId(only, domainId)));
        when(domains.countByWebsiteId(websiteId)).thenReturn(1L);

        assertThatThrownBy(() -> service.remove(websiteId, domainId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("at least one domain");
    }

    @Test
    void set_primary_demotes_the_previous_primary_and_updates_the_website() {
        WebsiteDomain current = new WebsiteDomain(websiteId, "kala.example.com");
        current.makePrimary();
        UUID currentId = UUID.randomUUID();
        WebsiteDomain candidate = new WebsiteDomain(websiteId, "kala-alt.example.com");
        UUID candidateId = UUID.randomUUID();
        when(domains.findById(candidateId)).thenReturn(Optional.of(withId(candidate, candidateId)));
        when(domains.findByWebsiteIdAndPrimaryTrue(websiteId))
            .thenReturn(Optional.of(withId(current, currentId)));

        var view = service.setPrimary(websiteId, candidateId);

        assertThat(view.primary()).isTrue();
        assertThat(current.isPrimary()).isFalse();
        assertThat(website.getDomain()).isEqualTo("kala-alt.example.com");
    }

    @Test
    void verify_marks_the_domain_verified() {
        WebsiteDomain entry = new WebsiteDomain(websiteId, "kala.example.com");
        UUID domainId = UUID.randomUUID();
        when(domains.findById(domainId)).thenReturn(Optional.of(withId(entry, domainId)));

        var view = service.verify(websiteId, domainId);

        assertThat(view.verified()).isTrue();
        assertThat(view.verifiedAt()).isNotNull();
    }

    private WebsiteDomain withId(WebsiteDomain domain, UUID id) {
        try {
            var field = WebsiteDomain.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(domain, id);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        return domain;
    }
}
