-- V42 — cart_entry.product_id must not block deleting a product.
--
-- V41 added the column with a plain foreign key, which made `DELETE FROM product`
-- fail while any cart referenced it. That is wrong in both directions:
--
--   * A cart is a transient shopping session. It must never be the reason a
--     merchandiser cannot remove a product from the catalogue.
--   * The row cannot outlive the product anyway — cart_entry.variant_id is
--     ON DELETE CASCADE, so deleting a product cascades product_variant and then
--     cart_entry. The line is already gone before this constraint has anything to
--     protect.
--
-- Caught by OrderPlacementIT's "the order is a snapshot: deleting the product
-- does not alter it", which deletes a product outright — exactly the operation a
-- cart must not veto.
--
-- A follow-up rather than an edit to V41 because V41 is already applied.
ALTER TABLE cart_entry DROP CONSTRAINT cart_entry_product_id_fkey;

ALTER TABLE cart_entry
    ADD CONSTRAINT cart_entry_product_id_fkey
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE;
