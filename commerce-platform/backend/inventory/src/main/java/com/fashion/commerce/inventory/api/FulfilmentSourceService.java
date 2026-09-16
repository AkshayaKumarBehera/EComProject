package com.fashion.commerce.inventory.api;

import java.util.UUID;

/**
 * Resolves the dispatch identity of a warehouse — read-only, like
 * {@code StoreDirectory} and for the same reason: the fulfilment path needs
 * to know who ships a parcel, and must not be able to re-contract a site as a
 * side effect of shipping from it.
 */
public interface FulfilmentSourceService {

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if no
     *         warehouse has this id, or 422 if the site names a partner that
     *         has since been deactivated — a parcel must not be handed to an
     *         operator we no longer have a contract with.
     */
    FulfilmentSource forWarehouse(UUID warehouseId);
}
