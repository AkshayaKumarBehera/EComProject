package com.fashion.commerce.sales.web;

import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentCustomer;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

/**
 * Who may use a cart through the storefront API.
 *
 * <p>An anonymous cart is reached by its id alone: a random UUID is the
 * bearer secret, as it is for guest carts on every mainstream platform. A cart
 * that belongs to a customer is reached only by that customer's own token, so
 * its id leaking (a shared screen, a log line) exposes nothing. Either way the
 * cart must belong to the store being browsed.
 *
 * <p>Every refusal is a 404, never a 403: answering "forbidden" would confirm
 * to a stranger that the id they guessed is a real cart.
 */
@Component
class StorefrontCartAccess {

    private final CartDirectory carts;
    private final StoreDirectory stores;

    StorefrontCartAccess(CartDirectory carts, StoreDirectory stores) {
        this.carts = carts;
        this.stores = stores;
    }

    void require(UUID cartId) {
        StoreContext context = StoreContextHolder.require();
        UUID storeId = stores.idForCode(context.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", context.storeCode()));
        CartDirectory.CartRef cart = carts.byId(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));

        boolean otherStore = !storeId.equals(cart.storeId());
        boolean someoneElses = cart.customerId() != null
            && !Objects.equals(cart.customerId(), CurrentCustomer.find().orElse(null));
        if (otherStore || someoneElses) {
            throw BusinessException.notFound("Cart", cartId);
        }
    }
}
