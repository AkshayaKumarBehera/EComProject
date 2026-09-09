package com.fashion.commerce.it;

import com.fashion.commerce.billing.api.CreditNoteService;
import com.fashion.commerce.billing.api.CreditNoteView;
import com.fashion.commerce.billing.domain.GstRegistration;
import com.fashion.commerce.billing.domain.LegalEntity;
import com.fashion.commerce.billing.persistence.GstRegistrationRepository;
import com.fashion.commerce.billing.persistence.LegalEntityRepository;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.domain.TaxRate;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.pricing.persistence.TaxRateRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Returns, from request to refund.
 *
 * <p>Indian apparel comes back at a rate no other category matches, so this is
 * an everyday path rather than an exception one. The properties that matter are
 * financial: the refund reverses what was actually charged, the credit note
 * reverses exactly the tax the invoice declared, and nothing goes back into
 * sellable stock without being looked at first.
 */
class ReturnsIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired ReturnService returns;
    @Autowired CreditNoteService creditNotes;
    @Autowired com.fashion.commerce.payment.api.PaymentService payments;
    @Autowired InventoryService inventory;
    @Autowired PriceRowRepository prices;
    @Autowired TaxRateRepository taxRates;
    @Autowired StockLevelRepository stock;
    @Autowired LegalEntityRepository entities;
    @Autowired GstRegistrationRepository registrations;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, product, variant, warehouse, customerId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-M");
        customerId = null;

        UUID taxClass = fixtures.taxClass("GST-APPAREL");
        jdbc.update("UPDATE product SET tax_class_id = ? WHERE id = ?", taxClass, product);
        tx.executeWithoutResult(s -> {
            Instant from = Instant.now().minus(365, ChronoUnit.DAYS);
            taxRates.save(new TaxRate(taxClass, new BigDecimal("0.0500"), BigDecimal.ZERO, from));
            taxRates.save(new TaxRate(taxClass, new BigDecimal("0.1200"), new BigDecimal("1000"), from));
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500")));
        });

        LegalEntity brand = tx.execute(s ->
            entities.save(new LegalEntity("BRAND-A", "Brand A Retail Pvt Ltd").pan("AAACI1195H")));
        UUID registration = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(brand.getId()).orElseThrow(),
            "19", "West Bengal", "19AAACI1195H1ZS", "WB")).getId());

        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, warehouse, 100);
        tx.executeWithoutResult(s -> stock.save(new StockLevel(variant, warehouse, 50)));

        // A refund needs something to reverse, so the store needs somewhere to
        // settle. Without this a prepaid order is placed but never paid for,
        // which is not a state a real prepaid order is ever in.
        jdbc.update("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES (?, 'stub', 'acct_test') ON CONFLICT DO NOTHING
            """, brand.getId());
        jdbc.update("""
            INSERT INTO store_merchant_account (store_id, merchant_account_id, priority)
            VALUES (?, (SELECT id FROM merchant_account WHERE merchant_id = 'acct_test'), 0)
            ON CONFLICT (store_id, merchant_account_id) DO NOTHING
            """, storeId);

        // A real delivery charge, because whether shipping comes back is one of
        // the rules under test and a free-delivery order cannot show it.
        jdbc.update("INSERT INTO delivery_mode (code, active) VALUES ('standard', true) "
                  + "ON CONFLICT (code) DO NOTHING");
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            SELECT ?, id, 'INR', 0, 99 FROM delivery_mode WHERE code = 'standard'
            ON CONFLICT DO NOTHING
            """, storeId);
    }

    // ------------------------------------------------------------- scaffolding

    /** Places an order for {@code quantity} units and marks it delivered. */
    private OrderView deliveredOrder(int quantity, String stateCode, String paymentMethod) {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, quantity);
        carts.setDeliveryMode(cart.id(), "standard");
        carts.setPaymentMethod(cart.id(), paymentMethod);

        OrderView order = tx.execute(s -> placement.place(new PlaceOrderCommand(
            cart.id(), "Ananya Sen", "9800000000", "12 Park Street", null,
            "Kolkata", stateCode, "700016", "ananya@example.com", customerId)));

        if (!"COD".equals(paymentMethod)) {
            // Authorised and captured. A delivered prepaid order has had its money
            // taken — refunding an authorisation that was never captured is
            // correctly refused by the ledger, so a fixture that skipped capture
            // would be testing an impossible state.
            var authorised = tx.execute(s -> payments.authorize(order.id(), storeId, "CARD",
                order.grandTotal(), "INR"));
            tx.executeWithoutResult(s -> payments.capture(authorised.transactionId()));
        }

        jdbc.update("UPDATE consignment SET delivered_at = now(), status = 'DELIVERED' "
                  + "WHERE order_id = ?", order.id());
        return order;
    }

    private List<UUID> orderEntryIds(OrderView order) {
        return jdbc.queryForList("SELECT id FROM order_entry WHERE order_id = ? ORDER BY position",
            UUID.class, order.id());
    }

    private ReturnView raise(OrderView order, int quantity, String destination) {
        return returns.request(new ReturnCommands.Request(order.orderNumber(),
            List.of(new ReturnCommands.Line(orderEntryIds(order).getFirst(), quantity)),
            "SIZE_ISSUE", "Runs small", destination), customerId);
    }

    /** Walks a raised return all the way to inspected, passing every line. */
    private ReturnView inspected(ReturnView raised, boolean pass) {
        returns.approve(raised.code());
        returns.schedulePickup(raised.code(), "Delhivery", "DL-1");
        returns.markInTransit(raised.code());
        returns.markReceived(raised.code());
        return returns.inspect(raised.code(),
            raised.lines().stream()
                .map(l -> new ReturnCommands.Inspection(l.id(), pass, pass ? "As new" : "Worn"))
                .toList(),
            "qc@example.com", pass ? "Fit to resell" : "Not resellable");
    }

    // ------------------------------------------------------------ eligibility

    @Test
    @DisplayName("an undelivered order cannot be returned")
    void undelivered_cannot_be_returned() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        OrderView order = tx.execute(s -> placement.place(new PlaceOrderCommand(
            cart.id(), "A", "9800000000", "1 Rd", null, "Kolkata", "19", "700016",
            "a@example.com", null)));

        assertThatThrownBy(() -> raise(order, 1, "ORIGINAL_INSTRUMENT"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not been delivered");
    }

    @Test
    @DisplayName("the return window is measured from delivery and closes")
    void window_closes() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        jdbc.update("UPDATE consignment SET delivered_at = now() - interval '30 days' "
                  + "WHERE order_id = ?", order.id());

        // Measured from delivery rather than from the order date: a parcel that
        // took two weeks would otherwise eat most of the window before it arrived.
        assertThatThrownBy(() -> raise(order, 1, "ORIGINAL_INSTRUMENT"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("window");
    }

    @Test
    @DisplayName("a non-returnable product is refused")
    void non_returnable_is_refused() {
        jdbc.update("UPDATE product SET returnable = false WHERE id = ?", product);
        OrderView order = deliveredOrder(1, "19", "PREPAID");

        assertThatThrownBy(() -> raise(order, 1, "ORIGINAL_INSTRUMENT"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cannot be returned");
    }

    @Test
    @DisplayName("more cannot be returned than was bought")
    void cannot_return_more_than_purchased() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");

        assertThatThrownBy(() -> raise(order, 3, "ORIGINAL_INSTRUMENT"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Only 2");
    }

    @Test
    @DisplayName("a second return counts what the first already claimed")
    void returns_in_flight_are_counted() {
        OrderView order = deliveredOrder(3, "19", "PREPAID");
        raise(order, 2, "ORIGINAL_INSTRUMENT");

        // Counting only settled returns would let a customer with two units on a
        // courier's van claim two more.
        assertThatThrownBy(() -> raise(order, 2, "ORIGINAL_INSTRUMENT"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Only 1");
    }

    @Test
    @DisplayName("a rejected return releases the units it was holding")
    void rejected_return_frees_the_units() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");
        ReturnView first = raise(order, 2, "ORIGINAL_INSTRUMENT");
        returns.reject(first.code(), "Outside policy");

        assertThatNoException().isThrownBy(() -> raise(order, 2, "ORIGINAL_INSTRUMENT"));
    }

    @Test
    @DisplayName("a cash order cannot refund to an instrument that does not exist")
    void cod_needs_a_destination() {
        OrderView order = deliveredOrder(1, "19", "COD");

        // Caught when the return is raised rather than at refund time — which is
        // after the goods have been collected and the customer is waiting.
        assertThatThrownBy(() -> raise(order, 1, "ORIGINAL_INSTRUMENT"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("paid in cash");
        assertThatNoException().isThrownBy(() -> raise(order, 1, "BANK_TRANSFER"));
    }

    // ---------------------------------------------------------- the lifecycle

    @Test
    @DisplayName("the ladder cannot be skipped")
    void transitions_are_ordered() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");

        // Refunding goods nobody has received is one careless call away without
        // an explicit transition table.
        assertThatThrownBy(() -> returns.refund(raised.code()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cannot go from REQUESTED");
        assertThatThrownBy(() -> returns.markReceived(raised.code()))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("every line must be inspected before the return settles")
    void inspection_must_be_complete() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");
        ReturnView raised = raise(order, 2, "ORIGINAL_INSTRUMENT");
        returns.approve(raised.code());
        returns.schedulePickup(raised.code(), "Delhivery", "DL-1");
        returns.markInTransit(raised.code());
        returns.markReceived(raised.code());

        // An uninspected line silently counts as failed, which would withhold a
        // refund nobody decided to withhold.
        assertThatThrownBy(() -> returns.inspect(raised.code(), List.of(),
            "qc@example.com", "nothing checked"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Every line must be inspected");
    }

    // -------------------------------------------------------------- the money

    @Test
    @DisplayName("a full return refunds the goods and the ₹99 delivery")
    void full_return_refunds_everything() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);

        ReturnView refunded = returns.refund(raised.code());

        assertThat(refunded.status()).isEqualTo("REFUNDED");
        assertThat(refunded.refundTotal())
            .as("nothing was kept, so the shipping goes back too")
            .isEqualByComparingTo("1599.00");
    }

    @Test
    @DisplayName("a partial return refunds the goods but keeps the delivery")
    void partial_return_keeps_delivery() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);

        ReturnView refunded = returns.refund(raised.code());

        // The parcel was still delivered and the customer kept one of the two.
        // Refunding shipping per line would pay ₹99 out once for every item in
        // the box.
        assertThat(refunded.refundTotal()).isEqualByComparingTo("1500.00");
    }

    @Test
    @DisplayName("returning the rest afterwards then refunds the delivery")
    void completing_the_return_releases_delivery() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");
        ReturnView first = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(first, true);
        returns.refund(first.code());

        ReturnView second = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(second, true);
        ReturnView refunded = returns.refund(second.code());

        // Once every unit has come back the order is fully returned, and the
        // shipping the customer paid is owed to them.
        assertThat(refunded.refundTotal()).isEqualByComparingTo("1599.00");
    }

    @Test
    @DisplayName("a discounted line refunds what was charged, not the list price")
    void discounted_line_refunds_the_charged_amount() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");

        // A discounted order line: ₹3000 of list price sold for ₹2400. The
        // promotions engine is not built yet, so the state is set directly —
        // but it is the state a discounted order is genuinely in, and it is the
        // only state where the two ways of computing a refund disagree.
        jdbc.update("""
            UPDATE order_entry SET discount_amount = 600, line_total = 2400,
                                   tax_amount = round(2400 - 2400 / 1.12, 2)
             WHERE order_id = ?
            """, order.id());

        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        ReturnView refunded = returns.refund(raised.code());

        // Half the line came back, so half of what was actually paid goes back.
        // Multiplying the unit price by the quantity instead would hand over
        // ₹1500 — the pre-discount amount the customer never paid.
        assertThat(refunded.refundTotal()).isEqualByComparingTo("1200.00");
    }

    @Test
    @DisplayName("a failed inspection refunds nothing and restocks nothing")
    void failed_qc_refunds_nothing() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, false);

        assertThatThrownBy(() -> returns.refund(raised.code()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("nothing to refund");
        assertThat(inventory.available(variant, warehouse))
            .as("a worn garment must not go back on the shelf")
            .isEqualTo(49);
    }

    @Test
    @DisplayName("passed goods go back into sellable stock")
    void passed_goods_are_restocked() {
        OrderView order = deliveredOrder(2, "19", "PREPAID");
        int afterOrder = inventory.available(variant, warehouse);

        ReturnView raised = raise(order, 2, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        returns.refund(raised.code());

        assertThat(inventory.available(variant, warehouse)).isEqualTo(afterOrder + 2);
    }

    @Test
    @DisplayName("a return cannot be refunded twice")
    void refund_is_not_repeatable() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        returns.refund(raised.code());

        assertThatThrownBy(() -> returns.refund(raised.code()))
            .isInstanceOf(BusinessException.class);
    }

    // --------------------------------------------------------- the credit note

    @Test
    @DisplayName("a refund issues a credit note against the original invoice")
    void refund_issues_a_credit_note() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        String invoice = jdbc.queryForObject(
            "SELECT invoice_number FROM consignment WHERE order_id = ?", String.class, order.id());

        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        ReturnView refunded = returns.refund(raised.code());

        CreditNoteView note = creditNotes.forReturn(refunded.id()).orElseThrow();
        assertThat(note.againstInvoice()).isEqualTo(invoice);
        // Its own series, so the invoice run keeps no holes.
        assertThat(note.noteNumber()).startsWith("WB-CN/").isNotEqualTo(invoice);
    }

    @Test
    @DisplayName("an intra-state credit note reverses CGST and SGST, never IGST")
    void intra_state_note_splits_cgst_sgst() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        ReturnView refunded = returns.refund(raised.code());

        CreditNoteView note = creditNotes.forReturn(refunded.id()).orElseThrow();
        assertThat(note.taxTreatment()).isEqualTo("INTRA_STATE");
        assertThat(note.igstAmount()).isEqualByComparingTo("0");
        // 12% of a ₹1500 gross line = 1500 - 1500/1.12 = 160.71, split in half.
        assertThat(note.cgstAmount().add(note.sgstAmount())).isEqualByComparingTo("160.71");
        assertThat(note.totalAmount()).isEqualByComparingTo("1500.00");
    }

    @Test
    @DisplayName("the halves add back to the whole even on an odd paisa")
    void tax_halves_reconcile() {
        OrderView order = deliveredOrder(1, "19", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        ReturnView refunded = returns.refund(raised.code());

        CreditNoteView note = creditNotes.forReturn(refunded.id()).orElseThrow();
        // Halving both and rounding each leaves the pair a paisa out, which
        // reconciles to nothing and is exactly what an auditor's totals surface.
        assertThat(note.taxableValue().add(note.cgstAmount()).add(note.sgstAmount())
            .add(note.igstAmount())).isEqualByComparingTo(note.totalAmount());
    }

    @Test
    @DisplayName("an inter-state credit note reverses IGST, never CGST or SGST")
    void inter_state_note_uses_igst() {
        OrderView order = deliveredOrder(1, "21", "PREPAID");
        ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
        inspected(raised, true);
        ReturnView refunded = returns.refund(raised.code());

        CreditNoteView note = creditNotes.forReturn(refunded.id()).orElseThrow();
        assertThat(note.taxTreatment()).isEqualTo("INTER_STATE");
        assertThat(note.cgstAmount()).isEqualByComparingTo("0");
        assertThat(note.sgstAmount()).isEqualByComparingTo("0");
        assertThat(note.igstAmount()).isEqualByComparingTo("160.71");
    }

    @Test
    @DisplayName("credit note numbers are sequential and gap-free")
    void credit_note_series_is_sequential() {
        for (int i = 0; i < 3; i++) {
            OrderView order = deliveredOrder(1, "19", "PREPAID");
            ReturnView raised = raise(order, 1, "ORIGINAL_INSTRUMENT");
            inspected(raised, true);
            returns.refund(raised.code());
        }

        assertThat(jdbc.queryForList(
            "SELECT note_number FROM credit_note ORDER BY note_number", String.class))
            .hasSize(3)
            .allSatisfy(n -> assertThat(n).startsWith("WB-CN/"))
            .satisfies(all -> assertThat(all.get(0)).endsWith("/000001"))
            .satisfies(all -> assertThat(all.get(2)).endsWith("/000003"));
    }

    @Test
    @DisplayName("a cash refund settles without touching a gateway")
    void cod_refund_needs_no_gateway() {
        OrderView order = deliveredOrder(1, "19", "COD");
        ReturnView raised = raise(order, 1, "BANK_TRANSFER");
        inspected(raised, true);

        ReturnView refunded = returns.refund(raised.code());

        // There is no authorisation to reverse. Calling refund on a transaction
        // that never captured anything would fail, and the credit note still has
        // to be issued.
        assertThat(refunded.status()).isEqualTo("REFUNDED");
        assertThat(refunded.creditNoteNumber()).isNotNull();
    }
}
