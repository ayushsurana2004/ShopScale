# Engineering Notes

## Phase 0
- **JDK 22 with Java 21 Target:** Local machine runs JDK 22, while `pom.xml` sets `<java.version>21</java.version>` so compiled bytecode remains compatible with Java 21 LTS.

## Phase 11 — k6 Load Test Observations
- **Machine & Conditions:** Local macOS (MacBook Air), `k6 run loadtest/product.js`, up to 100 looping VUs over 2m10s (5 stages), hitting cached product endpoint on `localhost:8080`.
- **Results:**
  - **Requests:** 1,336,542 (`10,281.02 req/s`)
  - **Error Rate (`http_req_failed`):** `0.00%` (0 failed)
  - **Checks Passed:** `100.00%` (6,682,710 / 6,682,710)
  - **Latency (`http_req_duration`):** avg `6.78ms`, min `245µs`, p50 `5.66ms`, p90 `12.32ms`, p95 `15.82ms`, p99 `27.16ms`, max `191.47ms`
- **Limitations:** Loopback (`localhost`) removes real internet latency, TLS, and network jitter; `k6` and the app share the same CPU; results reflect warm Redis-cached reads rather than write-heavy checkout load.
