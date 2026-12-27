SET LOCAL lock_timeout = '3s';

-- Old receipts have no reliable recording time.
ALTER TABLE delivery.attempts
    ADD COLUMN recorded_at timestamptz;

-- Future inserts that omit the column get the start time of their INSERT.
ALTER TABLE delivery.attempts
    ALTER COLUMN recorded_at SET DEFAULT statement_timestamp();