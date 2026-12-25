CREATE TABLE IF NOT EXISTS subscriptions.targets (
                                                     id           text PRIMARY KEY,
                                                     event_type   text NOT NULL,
                                                     callback_url text NOT NULL,
                                                     active       boolean NOT NULL
);