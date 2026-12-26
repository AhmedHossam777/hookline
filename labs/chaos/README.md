# Hookline chaos lab

Ingestion calls active subscribers in ascending ID order. For `lab.chaos.paid`, accounting
(`chaos-01`) goes before warehouse (`chaos-02`). Expect a slow success to delay warehouse
more than an immediate 503. A timeout can prevent the warehouse call entirely.

## Run locally

Run `mvn -pl chaos-receiver test` with JDK 25 or later. For the full experiment, start
[the local database and services](../m1/README.md), including Query on 8084. Stop the
ordinary receiver before selecting **Receiver · chaos** in IntelliJ. Both use port 8081.
The unauthenticated controls affect every request in that JVM. Keep it bound to loopback.

Use the project root and k6 v2.4.0. If k6 is outside your PATH, replace `k6` in the
commands with `"$HOME/.local/opt/hookline-k6-2.4.0/k6"`.

Reserve these IDs for this lab. Check the active targets before sending events.

```sh
curl -fsS -X PUT http://127.0.0.1:8082/subscriptions/chaos-01 -H 'Content-Type: application/json' -d '{"eventType":"lab.chaos.paid","receiver":"accounting","active":true}'
curl -fsS -X PUT http://127.0.0.1:8082/subscriptions/chaos-02 -H 'Content-Type: application/json' -d '{"eventType":"lab.chaos.paid","receiver":"warehouse","active":true}'
curl -fsS 'http://127.0.0.1:8082/internal/targets?type=lab.chaos.paid'
curl -fsS -X PUT 'http://127.0.0.1:8081/lab/receivers/warehouse?mode=FAST'
```

For a single timeout, use a fresh event ID on every run. Compare the report with the
receiver's start and finish logs for that ID.

```sh
curl -fsS -X PUT 'http://127.0.0.1:8081/lab/receivers/accounting?mode=HANG'
curl -sS --max-time 9 -w '\nHTTP %{http_code} in %{time_total}s\n' -H 'Content-Type: application/json' -d '{"id":"chaos-hang-2","eventType":"lab.chaos.paid","payload":{"orderId":42}}' http://127.0.0.1:8080/events
curl -fsS 'http://127.0.0.1:8084/reports?eventId=chaos-hang-2'
```

Run each case separately. The script checks both modes and both destinations before
starting six events per second for ten seconds. Each run keeps its events and receipts.

```sh
curl -fsS -X PUT 'http://127.0.0.1:8081/lab/receivers/accounting?mode=FAST'
k6 run --no-usage-report -e CASE=fast labs/chaos/ingestion.js

curl -fsS -X PUT 'http://127.0.0.1:8081/lab/receivers/accounting?mode=FAIL'
k6 run --no-usage-report -e CASE=fail labs/chaos/ingestion.js

curl -fsS -X PUT 'http://127.0.0.1:8081/lab/receivers/accounting?mode=SLOW'
k6 run --no-usage-report -e CASE=slow labs/chaos/ingestion.js

k6 run --no-usage-report -e CASE=limited labs/chaos/ingestion.js
```

## Local measurements

The four single-event probes took 123 ms for FAIL, 63 ms for FAST, 809 ms for SLOW
and 3.13 s for HANG. With SLOW, warehouse started after accounting finished waiting
750 ms. With HANG, ingestion returned 502 with no receipts. Accounting logged completion
at five seconds and warehouse never logged a start. Report reads sent no new webhooks.

| Case | Workers | Events | Attempts | Dropped starts | Producer p95 | Both receivers 2xx | Missed thresholds |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| fast | 8 | 60 | 120 | 0 | 65.2 ms | 100% | None |
| fail | 8 | 61 | 122 | 0 | 54.8 ms | 0% | Acceptance |
| slow | 8 | 61 | 122 | 0 | 797.7 ms | 100% | Latency |
| limited | 2 | 25 | 50 | 36 | 788.2 ms | 100% | Latency and drops |

All 207 receipt checks passed. The last three cases exited with code 99 as expected.
The fail case checks for accounting 503 followed by warehouse 204. The limited case
had too few workers to start 36 iterations, so those requests never reached ingestion.
Use the first event ID printed by k6 with `GET /reports?eventId=...` on port 8084.

## Restore the lab

Run these even after an interrupted test. The final GET should return `[]`.

```sh
curl -fsS -X DELETE http://127.0.0.1:8081/lab/receivers/accounting
curl -fsS -X DELETE http://127.0.0.1:8081/lab/receivers/warehouse
curl -fsS -X PUT http://127.0.0.1:8082/subscriptions/chaos-01 -H 'Content-Type: application/json' -d '{"eventType":"lab.chaos.paid","receiver":"accounting","active":false}'
curl -fsS -X PUT http://127.0.0.1:8082/subscriptions/chaos-02 -H 'Content-Type: application/json' -d '{"eventType":"lab.chaos.paid","receiver":"warehouse","active":false}'
curl -fsS 'http://127.0.0.1:8082/internal/targets?type=lab.chaos.paid'
```

Stop **Receiver · chaos**. Run `dev.hookline.receiver.ChaosReceiverApplication`
without the profile to restore warehouse 204, accounting 503 and no control routes.
