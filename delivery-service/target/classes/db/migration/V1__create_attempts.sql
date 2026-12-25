CREATE TABLE delivery.attempts
(
    event_id        text    NOT NULL,
    subscription_id text    NOT NULL,
    attempt_no      integer NOT NULL CHECK (attempt_no > 0),
    target_url      text    NOT NULL,
    status_code     integer NOT NULL CHECK (status_code BETWEEN 100 AND 599),
    PRIMARY KEY (event_id, subscription_id, attempt_no)
);