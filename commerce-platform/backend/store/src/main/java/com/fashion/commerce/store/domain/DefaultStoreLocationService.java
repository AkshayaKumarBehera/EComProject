package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreLocationService;
import com.fashion.commerce.store.persistence.StoreLocationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultStoreLocationService implements StoreLocationService {

    private final StoreLocationRepository locations;

    DefaultStoreLocationService(StoreLocationRepository locations) {
        this.locations = locations;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationView> listByStore(UUID storeId) {
        return locations.findByStoreIdOrderByCode(storeId).stream().map(this::toView).toList();
    }

    @Override
    @Transactional
    public LocationView create(UUID storeId, LocationCommand command) {
        StoreLocation location = new StoreLocation(storeId, command.code(), command.name(),
            command.addressLine1(), command.city(), command.country());
        applyFields(location, command);
        // The first location for a store is its primary by default — a real
        // existing answer instead of a cold start, matching Media's own
        // set-primary precedent for a first-uploaded asset.
        if (locations.findByStoreIdAndPrimaryTrue(storeId).isEmpty()) {
            location.setPrimary(true);
        }
        return toView(locations.save(location));
    }

    @Override
    @Transactional
    public LocationView update(UUID locationId, LocationCommand command) {
        StoreLocation location = require(locationId);
        location.rename(command.name());
        applyFields(location, command);
        return toView(location);
    }

    @Override
    @Transactional
    public void delete(UUID locationId) {
        locations.delete(require(locationId));
    }

    @Override
    @Transactional
    public LocationView setPrimary(UUID locationId) {
        StoreLocation location = require(locationId);
        locations.findByStoreIdAndPrimaryTrue(location.getStoreId())
            .forEach(l -> l.setPrimary(false));
        location.setPrimary(true);
        return toView(location);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationView> activeLocations(String country) {
        List<StoreLocation> found = (country == null || country.isBlank())
            ? locations.findByActiveTrue()
            : locations.findByActiveTrueAndCountry(country);
        return found.stream().map(this::toView).toList();
    }

    private void applyFields(StoreLocation location, LocationCommand command) {
        location.setAddressLine1(command.addressLine1());
        location.setAddressLine2(command.addressLine2());
        location.setCity(command.city());
        location.setRegion(command.region());
        location.setPostalCode(command.postalCode());
        location.setCountry(command.country());
        location.setContactName(command.contactName());
        location.setContactEmail(command.contactEmail());
        location.setContactPhone(command.contactPhone());
        location.setLatitude(command.latitude());
        location.setLongitude(command.longitude());
        location.setTimezone(command.timezone());
        location.setLocationType(command.locationType());
    }

    private StoreLocation require(UUID locationId) {
        return locations.findById(locationId)
            .orElseThrow(() -> BusinessException.notFound("StoreLocation", locationId.toString()));
    }

    private LocationView toView(StoreLocation l) {
        return new LocationView(l.getId(), l.getStoreId(), l.getCode(), l.getName(), l.getAddressLine1(),
            l.getAddressLine2(), l.getCity(), l.getRegion(), l.getPostalCode(), l.getCountry(),
            l.getContactName(), l.getContactEmail(), l.getContactPhone(), l.getLatitude(), l.getLongitude(),
            l.getTimezone(), l.getLocationType(), l.isActive(), l.isPrimary(),
            l.getRowVersion(), l.getCreatedAt(), l.getUpdatedAt());
    }
}
