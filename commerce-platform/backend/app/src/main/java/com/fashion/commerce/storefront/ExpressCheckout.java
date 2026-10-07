package com.fashion.commerce.storefront;

import com.fashion.commerce.sales.api.BillingAddress;
import com.fashion.commerce.sales.api.OrderPlacementService;
import com.fashion.commerce.sales.api.OrderView;
import com.fashion.commerce.sales.api.PlaceOrderCommand;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.geo.AddressRules;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.store.api.StoreDirectory;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressView;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Express checkout: a signed-in customer's default shipping and billing
 * addresses stand in for the address step.
 *
 * <p>Offered only when <b>all</b> of this holds, and each way it can fail has
 * its own reason so the storefront can say what to do about it:
 *
 * <ol>
 *   <li>the store has switched it on (Backoffice → Base Store → Configuration);</li>
 *   <li>the shopper is signed in — a guest has no address book;</li>
 *   <li>a default shipping address is set;</li>
 *   <li>a default billing address is set;</li>
 *   <li>the default shipping address is in the country the cart is priced for.</li>
 * </ol>
 *
 * <p><b>The server chooses the addresses.</b> The browser asks for express
 * checkout and names only the cart; it cannot supply or alter an address, so a
 * request cannot ship to — or bill — an address that is not in the signed-in
 * customer's own book. Placement still goes through the same
 * {@link OrderPlacementService}, so every ordinary rule applies: the address
 * format check, the cart-country check, stock, tax, the cash-on-delivery cap.
 *
 * <p>Express skips the address step only. Choosing how to pay, and paying, are
 * still the customer's own actions: nothing here moves money.
 */
@Service
public class ExpressCheckout {

    public enum Reason {
        NOT_ENABLED, SIGN_IN_REQUIRED, NO_DEFAULT_SHIPPING, NO_DEFAULT_BILLING, COUNTRY_MISMATCH
    }

    /** An address as the storefront shows it for confirmation. */
    public record Address(String recipientName, String phone, String line1, String line2,
                          String city, String state, String postalCode, String country) {}

    /** {@code reason} is null exactly when {@code available}. */
    public record Offer(boolean available, Reason reason, Address shipping, Address billing) {}

    private final StoreDirectory stores;
    private final AccountService accounts;
    private final OrderPlacementService placement;
    private final RegionDirectory regions;

    ExpressCheckout(StoreDirectory stores, AccountService accounts,
                    OrderPlacementService placement, RegionDirectory regions) {
        this.stores = stores;
        this.accounts = accounts;
        this.placement = placement;
        this.regions = regions;
    }

    /** What express checkout would do for this shopper right now. */
    public Offer offer(UUID storeId, Optional<UUID> customerId) {
        if (!enabled(storeId)) return refused(Reason.NOT_ENABLED, null, null);
        if (customerId.isEmpty()) return refused(Reason.SIGN_IN_REQUIRED, null, null);

        List<AddressView> book = accounts.addresses(customerId.get());
        AddressView shipping = book.stream().filter(AddressView::defaultShipping).findFirst().orElse(null);
        AddressView billing = book.stream().filter(AddressView::defaultBilling).findFirst().orElse(null);

        if (shipping == null) return refused(Reason.NO_DEFAULT_SHIPPING, null, summary(billing));
        if (billing == null) return refused(Reason.NO_DEFAULT_BILLING, summary(shipping), null);
        if (!country(shipping).equals(cartCountry(storeId))) {
            return refused(Reason.COUNTRY_MISMATCH, summary(shipping), summary(billing));
        }
        return new Offer(true, null, summary(shipping), summary(billing));
    }

    /**
     * Places the order for {@code cartId} with the customer's default addresses.
     *
     * @throws BusinessException 401 for a guest; 422 {@code express.unavailable}
     *         when {@link #offer} would not have offered it; whatever placement
     *         itself refuses, unchanged
     */
    public OrderView place(UUID storeId, Optional<UUID> customerId, UUID cartId) {
        if (customerId.isEmpty() && enabled(storeId)) {
            throw BusinessException.unauthorized("express.sign_in_required",
                "Sign in to use express checkout.");
        }
        Offer offer = offer(storeId, customerId);
        if (!offer.available()) {
            throw BusinessException.unprocessable("express.unavailable",
                "Express checkout is not available: " + offer.reason().name().toLowerCase(Locale.ROOT)
                    .replace('_', ' ') + ".");
        }

        // Re-read rather than trusting what offer() summarised: the address that
        // is used is the one in the book at this moment.
        List<AddressView> book = accounts.addresses(customerId.orElseThrow());
        AddressView shipping = book.stream().filter(AddressView::defaultShipping).findFirst().orElseThrow();
        AddressView billing = book.stream().filter(AddressView::defaultBilling).findFirst().orElseThrow();

        String country = country(shipping);
        boolean domestic = AddressRules.INDIA.equals(country);

        String stateCode = null;
        String region = null;
        if (domestic) {
            // India's tax position turns on the GST state code, and the address book
            // holds only the printed name. Better to ask for the address to be fixed
            // than to guess: a wrong code splits the tax the wrong way.
            stateCode = regions.resolve("IN", shipping.state()).map(RegionDirectory.Region::code)
                .orElseThrow(() -> BusinessException.unprocessable("express.address_unrecognised",
                    "The state on your default shipping address is not recognised. "
                        + "Please update it in your account."));
        } else {
            region = shipping.state();
        }

        return placement.place(new PlaceOrderCommand(cartId, shipping.recipientName(), shipping.phone(),
            shipping.line1(), withLandmark(shipping), shipping.city(), stateCode, shipping.postalCode(),
            null, customerId.get(), "DELIVERY", null, country, region, billingOf(billing)));
    }

    // ----------------------------------------------------------------- detail

    private boolean enabled(UUID storeId) {
        return stores.checkoutFlags(storeId)
            .map(StoreDirectory.CheckoutFlags::expressCheckoutEnabled).orElse(false);
    }

    /** The country this cart is priced for: the request's, else the store's own. */
    private String cartCountry(UUID storeId) {
        return CommerceContextHolder.find().map(CommerceContext::country)
            .filter(c -> c != null && !c.isBlank())
            .or(() -> stores.profile(storeId).map(StoreDirectory.StoreProfile::country))
            .map(c -> c.trim().toUpperCase(Locale.ROOT)).orElse(AddressRules.INDIA);
    }

    private static String country(AddressView address) {
        return AddressRules.countryOf(address.country());
    }

    /** A courier finds a house by its landmark; the order has no field for one, so it rides on line 2. */
    private static String withLandmark(AddressView a) {
        String joined = Stream.of(a.line2(), a.landmark())
            .filter(part -> part != null && !part.isBlank()).map(String::trim)
            .collect(Collectors.joining(", "));
        if (joined.isEmpty()) return null;
        return joined.length() > 200 ? joined.substring(0, 200) : joined;
    }

    private static BillingAddress billingOf(AddressView a) {
        return new BillingAddress(a.recipientName(), a.phone(), a.line1(), a.line2(), a.city(),
            a.state() == null ? "" : a.state(), a.postalCode() == null ? "" : a.postalCode(),
            country(a));
    }

    private static Address summary(AddressView a) {
        return a == null ? null : new Address(a.recipientName(), a.phone(), a.line1(), a.line2(),
            a.city(), a.state(), a.postalCode(), country(a));
    }

    private static Offer refused(Reason reason, Address shipping, Address billing) {
        return new Offer(false, reason, shipping, billing);
    }
}
