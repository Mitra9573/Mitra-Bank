-- Apply to a backed-up development database used by your Spring Boot app.
-- Requires existing public.customers(customer_id), public.transactions(transaction_id).
BEGIN;
CREATE TABLE public.notification_outbox (
    event_id UUID PRIMARY KEY,
    transaction_id BIGINT NOT NULL UNIQUE REFERENCES public.transactions(transaction_id),
    capture_mode VARCHAR(4) NOT NULL CHECK (capture_mode IN ('mock','real')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX ix_notification_outbox_pending ON public.notification_outbox(created_at)
    WHERE published_at IS NULL;

-- Manual test authorization only. Production must use proof-of-ownership
-- verification workflows. Contact changes invalidate an authorization by comparison.
CREATE TABLE public.notification_verified_contacts (
    customer_id BIGINT NOT NULL REFERENCES public.customers(customer_id),
    channel VARCHAR(5) NOT NULL CHECK (channel IN ('EMAIL','SMS')),
    destination VARCHAR(254) NOT NULL,
    verified_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (customer_id, channel)
);

CREATE TABLE public.notification_deliveries (
    delivery_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES public.notification_outbox(event_id),
    customer_id BIGINT NOT NULL REFERENCES public.customers(customer_id),
    direction VARCHAR(6) NOT NULL CHECK (direction IN ('DEBIT','CREDIT')),
    channel VARCHAR(5) NOT NULL CHECK (channel IN ('EMAIL','SMS')),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK
        (status IN ('PENDING','IN_FLIGHT','ACCEPTED','MOCK_SENT','FAILED','UNKNOWN','SKIPPED')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    claimed_at TIMESTAMPTZ,
    provider_id VARCHAR(255),
    last_result VARCHAR(64),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (event_id, direction, channel)
);
CREATE INDEX ix_notification_delivery_pending ON public.notification_deliveries(next_attempt_at)
    WHERE status = 'PENDING';
COMMIT;
