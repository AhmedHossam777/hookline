CREATE TABLE ingestion.events
(
    id         text PRIMARY KEY,
    event_type text  NOT NULL,
    payload    jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object')
);