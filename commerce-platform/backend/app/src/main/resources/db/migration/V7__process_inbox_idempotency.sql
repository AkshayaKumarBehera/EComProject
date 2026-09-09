-- ============================================================================
-- V7 — Inbound event idempotency, and removal of the duplicate outbox.
--
-- The fulfilment saga is resumed by named events arriving from outside: a
-- payment webhook, a courier callback, a store confirming a pick. All of those
-- can and will be delivered more than once, so the inbox needs a deduplication
-- key. Without one, a webhook retried by the provider advances the process twice.
-- ============================================================================

-- The pre-existing UNIQUE (process_id, event_name, received_at) cannot
-- deduplicate: received_at differs on every delivery, which is precisely what a
-- retry looks like. The provider's own event id is the stable key.
ALTER TABLE process_event_inbox
    ADD COLUMN event_key VARCHAR(200);

CREATE UNIQUE INDEX uq_process_event_inbox_key
    ON process_event_inbox (process_id, event_name, event_key)
    WHERE event_key IS NOT NULL;

-- Which handler consumed it, for tracing a transition back to its cause.
ALTER TABLE process_event_inbox
    ADD COLUMN resulting_state VARCHAR(60);

-- ---------------------------------------------------------------------------
-- Two outbox tables is a trap: eventually something writes to the wrong one and
-- the events are never dispatched. `event_outbox` was an earlier sketch with no
-- retry, backoff or error columns, is referenced by no code, and is superseded
-- by `outbox_event` (V2). Removing it now, while it is provably unused, is far
-- cheaper than discovering the ambiguity later.
DROP TABLE IF EXISTS event_outbox;
