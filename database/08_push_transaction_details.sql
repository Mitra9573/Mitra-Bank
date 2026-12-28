-- Execute each statement separately with auto-commit enabled.

ALTER TABLE public.customer_push_registrations
ADD COLUMN IF NOT EXISTS details_enabled_at TIMESTAMPTZ;

ALTER TABLE public.customer_push_deliveries
ADD COLUMN IF NOT EXISTS transfer_event_id UUID;
