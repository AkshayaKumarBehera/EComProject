package com.fashion.commerce.retail.api;

import java.util.Optional;
import java.util.UUID;

/**
 * POS boundary. A completed sale must reserve and then commit stock through
 * {@code InventoryService}; it must never maintain an independent POS count.
 * The offline journal, tender/terminal protocol and reconciliation remain
 * separate implementation concerns.
 */
public interface PointOfSaleService {

    Optional<PosTerminal> terminal(String terminalCode);

    record PosTerminal(UUID storeLocationId, String code, String status) {}
}
