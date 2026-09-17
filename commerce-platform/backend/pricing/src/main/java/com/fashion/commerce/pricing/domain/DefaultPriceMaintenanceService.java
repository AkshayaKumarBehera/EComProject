package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.pricing.api.PriceCommand;
import com.fashion.commerce.pricing.api.PriceMaintenanceService;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
class DefaultPriceMaintenanceService implements PriceMaintenanceService {

    private final PriceRowRepository rows;
    private final ProductQueryService products;
    private final PricingEvents events;

    DefaultPriceMaintenanceService(PriceRowRepository rows, ProductQueryService products,
                                   PricingEvents events) {
        this.rows = rows;
        this.products = products;
        this.events = events;
    }

    @Override
    @Transactional
    public UUID priceVariant(UUID variantId, PriceCommand command) {
        VariantSummary variant = products.findVariant(variantId)
            .orElseThrow(() -> BusinessException.notFound("Variant", variantId));

        validate(command);
        rejectOverlap(variantId, null, command, null);

        PriceRow saved = rows.save(apply(
            PriceRow.forVariant(variantId, command.currency(), command.amount()), command));

        events.priceChanged(variant.productId(), variant.productCode(), "priced");
        return saved.getId();
    }

    @Override
    @Transactional
    public UUID priceProduct(UUID productId, PriceCommand command) {
        ProductSummary product = products.findById(productId)
            .orElseThrow(() -> BusinessException.notFound("Product", productId));

        validate(command);
        rejectOverlap(null, productId, command, null);

        PriceRow saved = rows.save(apply(
            PriceRow.forProduct(productId, command.currency(), command.amount()), command));

        events.priceChanged(productId, product.code(), "priced");
        return saved.getId();
    }

    @Override
    @Transactional
    public void reprice(UUID priceRowId, BigDecimal amount, BigDecimal mrp) {
        PriceRow row = require(priceRowId);
        checkMoney(amount, mrp);
        row.reprice(amount, mrp);
        announce(row, "repriced");
    }

    @Override
    @Transactional
    public void withdraw(UUID priceRowId) {
        PriceRow row = require(priceRowId);
        Instant now = Instant.now();

        // Already ended: withdrawing again would move the end date backwards and
        // rewrite what the price was during a window that has closed.
        if (row.getValidTo() != null && !row.getValidTo().isAfter(now)) return;

        row.withdraw(now);
        announce(row, "withdrawn");
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminPriceRow> listForVariant(UUID variantId) {
        return rows.findByVariantIdOrderByCreatedAtDesc(variantId).stream().map(this::view).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminPriceRow> listForProduct(UUID productId) {
        return rows.findByProductIdOrderByCreatedAtDesc(productId).stream().map(this::view).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogPriceRow> exportCatalog(String currency) {
        return rows.exportCatalog(currency).stream()
            .map(row -> new CatalogPriceRow((String) row[0], (String) row[1], (String) row[2],
                (String) row[3], (BigDecimal) row[4], (BigDecimal) row[5]))
            .toList();
    }

    private AdminPriceRow view(PriceRow row) {
        return new AdminPriceRow(row.getId(), row.getAmount(), row.getMrp(), row.getCurrency(),
            row.getStoreId(), row.getSegmentId(), row.getMinQty(),
            row.getValidFrom(), row.getValidTo(), row.isValidAt(Instant.now()));
    }

    // ------------------------------------------------------------ validation

    private void validate(PriceCommand command) {
        checkMoney(command.amount(), command.mrp());

        if (command.validFrom() != null && command.validTo() != null
                && !command.validFrom().isBefore(command.validTo())) {
            // A window that ends before it starts is valid at no instant, so the
            // price silently never applies — the worst kind of pricing bug,
            // because everything looks configured.
            throw BusinessException.unprocessable("price.invalid_window",
                "A price cannot end before it starts");
        }
    }

    private void checkMoney(BigDecimal amount, BigDecimal mrp) {
        if (amount == null || amount.signum() <= 0) {
            throw BusinessException.unprocessable("price.not_positive",
                "A price must be greater than zero");
        }
        if (mrp != null && mrp.compareTo(amount) < 0) {
            // MRP is the *maximum* retail price. Selling above it is an offence
            // under the Legal Metrology (Packaged Commodities) Rules, so this is
            // a legal constraint rather than a merchandising preference — and it
            // is exactly the sort of thing a bulk import gets wrong by swapping
            // two columns.
            throw BusinessException.unprocessable("price.above_mrp",
                "A selling price of %s exceeds the MRP of %s".formatted(amount, mrp));
        }
    }

    /**
     * Refuses a second row that would compete with an existing one.
     *
     * <p>The resolver settles equal-specificity ties in the shopper's favour,
     * which is the right thing to do at read time and the wrong thing to rely
     * on. Two rows that disagree mean nobody can say what a product costs by
     * looking at the data, and the cheaper one wins silently — including when
     * the cheaper one was the typo.
     */
    private void rejectOverlap(UUID variantId, UUID productId, PriceCommand command,
                               UUID excludeId) {
        List<PriceRow> clashing = rows.findOverlapping(
            str(variantId), str(productId), null,
            str(command.storeId()), str(command.marketId()), str(command.segmentId()),
            command.currency(), command.minQty(),
            command.validFrom(), command.validTo(), str(excludeId), Instant.now());

        if (!clashing.isEmpty()) {
            throw BusinessException.conflict("price.overlaps",
                "A price for this target already applies over that period. "
              + "Withdraw or re-date it first.");
        }
    }

    private static String str(UUID id) { return id == null ? null : id.toString(); }

    // ----------------------------------------------------------------- detail

    private PriceRow apply(PriceRow row, PriceCommand command) {
        return row.mrp(command.mrp())
                  .store(command.storeId())
                  .market(command.marketId())
                  .segment(command.segmentId())
                  .minQty(command.minQty())
                  .window(command.validFrom(), command.validTo());
    }

    private PriceRow require(UUID priceRowId) {
        return rows.findById(priceRowId)
            .orElseThrow(() -> BusinessException.notFound("Price", priceRowId));
    }

    /**
     * Announces against whichever product the row belongs to.
     *
     * <p>A variant row has to be resolved to its style, because that is the
     * aggregate consumers project. A group row has no single product, which is
     * why group pricing is not offered by this service.
     */
    private void announce(PriceRow row, String reason) {
        if (row.getVariantId() != null) {
            products.findVariant(row.getVariantId()).ifPresent(variant ->
                events.priceChanged(variant.productId(), variant.productCode(), reason));
        } else if (row.getProductId() != null) {
            products.findById(row.getProductId()).ifPresent(product ->
                events.priceChanged(product.id(), product.code(), reason));
        }
    }
}
