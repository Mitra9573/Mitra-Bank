-- Demo SMS-only migration. Existing manually approved enrollments are preserved.
BEGIN;
ALTER TABLE public.demo_sms_testers
    ADD COLUMN IF NOT EXISTS self_enrolled BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX IF NOT EXISTS ix_demo_sms_verify_recent
    ON public.demo_sms_jobs(created_at, destination, customer_id)
    WHERE kind='VERIFY';
COMMIT;
