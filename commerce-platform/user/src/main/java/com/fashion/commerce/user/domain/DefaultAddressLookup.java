package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.AddressCommand;
import com.fashion.commerce.user.api.AddressLookup;
import com.fashion.commerce.user.api.AddressView;
import com.fashion.commerce.user.persistence.AddressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
class DefaultAddressLookup implements AddressLookup {

    private final AddressRepository addresses;

    DefaultAddressLookup(AddressRepository addresses) {
        this.addresses = addresses;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AddressView> byId(UUID addressId) {
        return addresses.findById(addressId).map(DefaultAddressLookup::toView);
    }

    @Override
    @Transactional
    public AddressView createDetached(AddressCommand command) {
        Address address = new Address(null, command.recipientName(), command.phone(),
            command.line1(), command.city(), command.state(), command.postalCode())
            .label(command.label()).line2(command.line2()).landmark(command.landmark());
        return toView(addresses.save(address));
    }

    @Override
    @Transactional
    public Optional<AddressView> updateDetached(UUID addressId, AddressCommand command) {
        return addresses.findById(addressId)
            // An owned address is somebody's saved address. Editing it through a
            // cart would rewrite an entry in their book as a side effect of
            // changing where one order ships.
            .filter(a -> a.getCustomerId() == null)
            .map(a -> {
                a.update(command.recipientName(), command.phone(), command.line1(),
                    command.line2(), command.landmark(), command.city(),
                    command.state(), command.postalCode());
                a.label(command.label());
                return toView(a);
            });
    }

    @Override
    @Transactional
    public void deleteIfDetached(UUID addressId) {
        addresses.findById(addressId)
            .filter(a -> a.getCustomerId() == null)
            .ifPresent(addresses::delete);
    }

    /**
     * Neither default flag can be true here: a detached address belongs to no
     * customer, so there is no profile for it to be the default on.
     */
    private static AddressView toView(Address a) {
        return new AddressView(a.getId(), a.getLabel(), a.getRecipientName(), a.getPhone(),
            a.getLine1(), a.getLine2(), a.getLandmark(), a.getCity(), a.getState(),
            a.getPostalCode(), a.getCountry(), false, false);
    }
}
