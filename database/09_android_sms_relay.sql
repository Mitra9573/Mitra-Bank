-- DEMO ONLY. Apply first to a backed-up test database.
-- Independent from the Twilio/email/Firebase tables.
BEGIN;
CREATE TABLE IF NOT EXISTS public.demo_sms_testers (
    slot SMALLINT PRIMARY KEY CHECK (slot BETWEEN 1 AND 10),
    customer_id BIGINT NOT NULL UNIQUE REFERENCES public.customers(customer_id),
    destination VARCHAR(16) NOT NULL UNIQUE CHECK (destination ~ '^\+91[0-9]{10}$'),
    approved_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    approved_until TIMESTAMPTZ NOT NULL DEFAULT now() + interval '30 days',
    verified_at TIMESTAMPTZ,
    consented_at TIMESTAMPTZ,
    challenge_id UUID,
    challenge_hash BYTEA,
    challenge_expires TIMESTAMPTZ,
    challenge_attempts INTEGER NOT NULL DEFAULT 0 CHECK (challenge_attempts BETWEEN 0 AND 5)
);
CREATE TABLE IF NOT EXISTS public.demo_sms_jobs (
    job_id UUID PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES public.customers(customer_id),
    event_id UUID REFERENCES public.notification_outbox(event_id),
    kind VARCHAR(6) NOT NULL CHECK (kind IN ('VERIFY','DEBIT','CREDIT')),
    destination VARCHAR(16) NOT NULL,
    body TEXT,
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','CLAIMED','SENT','DELIVERED','FAILED','UNKNOWN','CANCELLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    claimed_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    provider_id VARCHAR(128),
    UNIQUE (event_id, kind),
    CHECK ((kind='VERIFY' AND event_id IS NULL) OR (kind IN ('DEBIT','CREDIT') AND event_id IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS ix_demo_sms_pending ON public.demo_sms_jobs(created_at)
    WHERE status='PENDING';
CREATE INDEX IF NOT EXISTS ix_demo_sms_claimed ON public.demo_sms_jobs(claimed_at);
COMMIT;
