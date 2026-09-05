-- ============================================================================
-- V4 — Make variant-deletion behaviour match its documented intent.
--
-- Found by the order-snapshot test. Both references below were declared with no
-- ON DELETE action, which means PostgreSQL refuses the delete outright — so
-- `order_entry.variant_id`'s own comment ("nullable: product may be deleted
-- later") described a behaviour the constraint made impossible.
--
-- An order line and a cart line want opposite treatment, which is why they were
-- easy to get wrong:
--   * order_entry is a historical record. The line must survive the product,
--     carrying its own sku / product_name / price snapshot. -> SET NULL
--   * cart_entry is transient. A withdrawn product should leave the cart rather
--     than block its own deletion forever.                  -> CASCADE
-- ============================================================================

ALTER TABLE order_entry
    DROP CONSTRAINT order_entry_variant_id_fkey,
    ADD CONSTRAINT order_entry_variant_id_fkey
        FOREIGN KEY (variant_id) REFERENCES product_variant(id) ON DELETE SET NULL;

ALTER TABLE cart_entry
    DROP CONSTRAINT cart_entry_variant_id_fkey,
    ADD CONSTRAINT cart_entry_variant_id_fkey
        FOREIGN KEY (variant_id) REFERENCES product_variant(id) ON DELETE CASCADE;
