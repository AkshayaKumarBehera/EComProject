package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccProductMapper;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.user.api.AddressLookup;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Between this platform's cart and OOTB's {@code CartWsDTO}.
 *
 * <p>Entry numbers are assigned here, from the cart's own line order, because
 * they are a presentation concern: the domain identifies a line by its variant,
 * and nothing inside the cart needs to know it is "line 2".
 */
@Component
class OccCartMapper {

    private final AddressLookup addresses;

    OccCartMapper(AddressLookup addresses) {
        this.addresses = addresses;
    }

    OccDtos.Cart cart(CartView cart, OccDtos.DeliveryMode mode, OccAddressMapper addressMapper) {
        List<OccDtos.OrderEntry> entries = entries(cart);

        return new OccDtos.Cart(
            cart.id().toString(),
            // Only ever set on the response that creates a guest cart. On every
            // other read it is null, so the credential is not echoed back.
            cart.guestToken(),
            "cartWsDTO",
            entries.stream().mapToInt(e -> e.quantity().intValue()).sum(),
            price(cart.subtotal(), cart.currency()),
            // totalPrice is the amount payable. Indian B2C is gross-priced, so
            // it already includes GST — totalPriceWithTax is the same number
            // rather than a second, larger one.
            price(cart.grandTotal(), cart.currency()),
            price(cart.grandTotal(), cart.currency()),
            price(cart.taxTotal(), cart.currency()),
            price(cart.deliveryCost(), cart.currency()),
            price(cart.discountTotal(), cart.currency()),
            mode,
            deliveryAddress(cart, addressMapper),
            entries,
            Boolean.FALSE,                       // gross pricing, not net
            cart.calculated(),
            null,
            cart.paymentMethod(),
            cart.name(), cart.description(),
            cart.savedAt() == null ? null : cart.savedAt().toString());
    }

    List<OccDtos.OrderEntry> entries(CartView cart) {
        List<CartView.CartLine> lines = cart.lines();
        return java.util.stream.IntStream.range(0, lines.size())
            .mapToObj(i -> entry(i, lines.get(i), cart.currency()))
            .toList();
    }

    OccDtos.OrderEntry entry(int entryNumber, CartView.CartLine line, String currency) {
        return new OccDtos.OrderEntry(entryNumber, (long) line.quantity(),
            price(line.unitPrice(), currency),
            price(line.lineTotal(), currency),
            new OccDtos.Product(line.sku(), line.sku(), null, null, null, null,
                Boolean.TRUE, null, null, null, null, null, null, null,
                null, null, null, null),
            Boolean.TRUE);
    }

    /**
     * The OCC status vocabulary, so a stock storefront can branch on it.
     *
     * <p>{@code success} is not "the request was accepted" — it means the cart
     * now holds exactly what was asked for. A partial add reports the shortfall
     * rather than a 200 that quietly delivered less.
     */
    OccDtos.CartModification modification(String statusCode, int requested, int applied,
                                          OccDtos.OrderEntry entry, String message) {
        return new OccDtos.CartModification(statusCode, (long) applied, (long) applied,
            entry, message, Boolean.FALSE);
    }

    OccDtos.CartModification modification(CartService.CartIssue issue) {
        return new OccDtos.CartModification(issue.statusCode(),
            (long) issue.allowedQuantity(), (long) issue.allowedQuantity(),
            null, issue.message(), Boolean.FALSE);
    }

    private OccDtos.Address deliveryAddress(CartView cart, OccAddressMapper addressMapper) {
        UUID addressId = cart.deliveryAddressId();
        if (addressId == null) return null;
        return addresses.byId(addressId).map(addressMapper::view).orElse(null);
    }

    static OccDtos.Price price(BigDecimal amount, String currency) {
        if (amount == null) return null;
        return new OccDtos.Price(currency, amount, "BUY",
            OccProductMapper.formatted(amount), null, null);
    }
}
