 \set ON_ERROR_STOP on
\getenv sub_password SUBSCRIPTION_DB_PASSWORD
\getenv del_password DELIVERY_DB_PASSWORD
\getenv ing_password INGESTION_DB_PASSWORD

BEGIN;

SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', name, password)
FROM (VALUES ('sub_app', :'sub_password'),
             ('del_app', :'del_password'),
             ('ing_app', :'ing_password')) AS roles(name, password)
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = roles.name)
\gexec

REVOKE CREATE ON SCHEMA public FROM PUBLIC;
CREATE SCHEMA IF NOT EXISTS subscriptions AUTHORIZATION sub_app;
CREATE SCHEMA IF NOT EXISTS delivery AUTHORIZATION del_app;
CREATE SCHEMA IF NOT EXISTS ingestion AUTHORIZATION ing_app;
REVOKE ALL ON SCHEMA subscriptions, delivery, ingestion FROM PUBLIC;

ALTER ROLE sub_app IN DATABASE hookline_m1 SET search_path TO subscriptions;
ALTER ROLE del_app IN DATABASE hookline_m1 SET search_path TO delivery;
ALTER ROLE ing_app IN DATABASE hookline_m1 SET search_path TO ingestion;

COMMIT;
