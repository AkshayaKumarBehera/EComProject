package com.fashion.commerce.store.domain;

import com.fashion.commerce.store.api.StoreLocationService.LocationCommand;
import com.fashion.commerce.store.persistence.StoreLocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DefaultStoreLocationServiceTest {

    private StoreLocationRepository locations;
    private DefaultStoreLocationService service;
    private UUID storeId;

    @BeforeEach
    void setUp() {
        locations = mock(StoreLocationRepository.class);
        service = new DefaultStoreLocationService(locations);
        storeId = UUID.randomUUID();
        when(locations.save(any(StoreLocation.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private LocationCommand command(String code) {
        return new LocationCommand(code, "Flagship Store", "12 MG Road", null, "Bengaluru",
            "Karnataka", "560001", "IN", null, null, null, null, null, null, null);
    }

    @Test
    void the_first_location_for_a_store_becomes_primary_automatically() {
        when(locations.findByStoreIdAndPrimaryTrue(storeId)).thenReturn(List.of());

        var view = service.create(storeId, command("BLR-01"));

        assertThat(view.primary()).isTrue();
    }

    @Test
    void a_second_location_is_not_primary_by_default() {
        StoreLocation existingPrimary = new StoreLocation(storeId, "BLR-01", "Flagship", "12 MG Road",
            "Bengaluru", "IN");
        existingPrimary.setPrimary(true);
        when(locations.findByStoreIdAndPrimaryTrue(storeId)).thenReturn(List.of(existingPrimary));

        var view = service.create(storeId, command("BLR-02"));

        assertThat(view.primary()).isFalse();
    }

    @Test
    void setting_primary_demotes_every_sibling_location() {
        StoreLocation first = new StoreLocation(storeId, "BLR-01", "Flagship", "12 MG Road", "Bengaluru", "IN");
        first.setPrimary(true);
        StoreLocation second = new StoreLocation(storeId, "BLR-02", "Outlet", "45 Brigade Road", "Bengaluru", "IN");
        UUID secondId = UUID.randomUUID();

        when(locations.findById(secondId)).thenReturn(Optional.of(second));
        when(locations.findByStoreIdAndPrimaryTrue(storeId)).thenReturn(List.of(first));

        var view = service.setPrimary(secondId);

        assertThat(view.primary()).isTrue();
        assertThat(first.isPrimary()).isFalse();
    }
}
