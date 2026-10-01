-- V44 — A Website names the Channel it serves.
--
-- `store_channel` has existed since Store Management Phase 3 and nothing has
-- ever resolved one per request, so CommerceContext.channelId has been null
-- since it was introduced. The missing link was never the column on the context
-- — it was that no entity said which channel a request belongs to.
--
-- The Website is the right owner. A channel is *how* a customer reaches the
-- business — web, app, marketplace, kiosk, call centre — and a Website is the
-- entry point they reached it through. Putting it on the Market instead would
-- say a shopper's channel depends on which country they are buying in, which is
-- not what a channel is.
--
-- Nullable, and not backfilled. A store with no channels configured has none to
-- point at, and inventing one during a deployment would put every existing
-- website into a channel nobody chose. A null channel resolves to a null
-- channelId, exactly as today.
ALTER TABLE website ADD COLUMN channel_id UUID REFERENCES store_channel(id);

CREATE INDEX idx_website_channel ON website (channel_id) WHERE channel_id IS NOT NULL;

-- The cart carries it too, so a basket records how it was being shopped. Orders
-- already had the column from V40 and were storing null, because nothing
-- resolved a channel to put there.
ALTER TABLE cart ADD COLUMN channel_id UUID REFERENCES store_channel(id);

COMMENT ON COLUMN website.channel_id IS
    'The channel this website serves. Resolved into CommerceContext and carried onto carts and orders.';
