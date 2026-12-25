# Hookline local PostgreSQL

Run `docker compose up -d --wait` from the project root. PostgreSQL 17 listens on `127.0.0.1:55433`. The named volume keeps the database when you run `docker compose down`.

| Service | Port | Login | Default schema in `hookline_m1` |
| --- | --- | --- | --- |
| Subscription | 8082 | `sub_app` | `subscriptions` |
| Delivery | 8083 | `del_app` | `delivery` |
| Ingestion | 8080 | `ing_app` | `ingestion` |

Start each application from IntelliJ with the project root or its service directory as the working directory. Spring reads that service's `.db.env`. The administrator password stays in `labs/m1/.db.env`. Each service also accepts its password from the corresponding environment variable.

Check the database with `docker compose ps`. With the services running, check each one at `http://127.0.0.1:<port>/actuator/health`.

## First use on a new machine

For a **new volume**, generate local passwords from the project root before starting Compose. This Bash command leaves existing files intact.

```bash
(
  set -euC
  umask 077
  for entry in labs/m1:POSTGRES_PASSWORD subscription-service:SUBSCRIPTION_DB_PASSWORD delivery-service:DELIVERY_DB_PASSWORD ingestion-service:INGESTION_DB_PASSWORD; do
    file="${entry%:*}/.db.env"
    if [ ! -e "$file" ]; then
      password=$(openssl rand -hex 24)
      printf '%s=%s\n' "${entry#*:}" "$password" > "$file"
    fi
  done
)
```

Compose runs `labs/m1/bootstrap.sql` when PostgreSQL initializes the volume. It creates the three logins and schemas. Keep the original password files while using that volume. Editing a file alone will not change an existing PostgreSQL password.

## Subscription database

On startup, Flyway applies the migrations in `subscription-service/src/main/resources/db/migration` to the `subscriptions` schema. The first migration creates `targets` or keeps the table and its rows if you already ran `targets.sql`. Hibernate then validates the JPA mapping.

With JDK 25 or later and Docker running, use `mvn -pl subscription-service -am test` from the project root. The tests start a separate PostgreSQL 17 container and leave the Compose database untouched.
