# Feature Flag Platform Service

A small internal platform capability, built the way a shared capability that several teams
depend on should be built: a Spring Boot REST service for evaluating and managing feature flags
(global toggle, percentage rollout, per-tenant override), a lightweight client library other
services would import to call it safely, API-key-based security with read/admin roles, and
request-level observability (trace ID propagation, structured JSON logs, Prometheus metrics).

Built as a portfolio demonstration (no proprietary code or employer data involved).

## What it demonstrates

- **Atomic, lock-free flag storage**: the full flag set lives behind a single
  `AtomicReference`, so a bulk refresh swaps the whole map in one operation. Readers either see
  the old map in full or the new map in full, never a half-updated one. Proven with a 50-reader
  concurrency test running against a background thread that refreshes continuously.
- **Deterministic percentage rollout**: the same user lands in the same bucket on every call, so
  a 30 percent rollout is a stable cohort, not a coin flip per request.
- **A resilient client library**: callers get a fresh value from cache without a network call,
  a stale cached value if the flag service is unreachable, and only fall through to their own
  default if nothing has ever been fetched.
- **API-key security with two roles**: a read-only key can evaluate flags; only an admin key can
  create or change them.
- **Request-level observability**: every request gets a trace ID (generated or propagated from
  the caller), echoed back in the response header and attached to every structured JSON log line
  for that request. Metrics exposed via Micrometer/Prometheus.

## A real bug the test suite caught

The first version of the rollout bucketing picked a fresh random number on every call instead of
hashing the user ID:

```java
private int bucketFor(String flagKey, String userId) {
    return new java.util.Random().nextInt(100);
}
```

That looks fine in a quick manual check (ask for a 50 percent rollout, get roughly half true/half
false). What it actually does is turn every single evaluation into an independent coin flip for
the same user -- a user could see a feature enabled on one page load and disabled on a refresh of
the exact same page, with no code change and no deploy in between. The classic "why does this
feature flicker" bug reports that are maddening to track down precisely because nothing in the
system actually changed between the two requests.

`FlagEvaluatorTest.rolloutIsConsistentForTheSameUserAcrossManyCalls` failed immediately against
that version (same user, same flag, 100 calls, expecting the same answer every time). The fix
replaces the random draw with a deterministic hash of `(flagKey, userId)`, so the same user always
lands in the same 0-99 bucket for that flag.

## Architecture

```mermaid
flowchart TD
    CallerService[Calling service] --> ClientLib[FeatureFlagClient local cache]
    ClientLib -- cache fresh --> CachedResult[Return cached value, no network call]
    ClientLib -- cache stale or missing --> HttpCall[HTTP call with API key and trace id]
    HttpCall --> TraceFilter[Trace id filter]
    TraceFilter --> SecurityFilter[Api key security filter]
    SecurityFilter -- invalid key --> Reject[403 response]
    SecurityFilter -- valid key --> Controller[Flag controller]
    Controller --> Evaluator[Flag evaluator]
    Evaluator --> Repository[Flag repository, atomic snapshot]
    Repository --> Evaluator
    Evaluator --> Controller
    Controller --> HttpCall
    HttpCall -- success --> ClientLib
    HttpCall -- transport failure --> Fallback[Serve stale cache, else caller default]
    Admin[Admin caller] --> AdminPut[Put flag definition, admin key only]
    AdminPut --> SecurityFilter
    Controller --> Repository
```

## Request sequence: fresh evaluation, then a transport failure later

```mermaid
sequenceDiagram
    participant S as Calling service
    participant C as FeatureFlagClient
    participant G as Flag service
    participant E as Evaluator
    participant R as Repository

    S->>C: isEnabled checkout, user-42
    C->>G: GET evaluate, api key, trace id
    G->>E: evaluate checkout, tenant, user-42
    E->>R: find checkout
    R-->>E: flag definition
    E-->>G: true
    G-->>C: 200, enabled true, trace id echoed
    C-->>S: true, cached locally

    S->>C: isEnabled checkout, user-42, later
    C->>G: GET evaluate, cache expired
    G--xC: connection failed
    C-->>S: stale cached value returned, no exception thrown
```

## Running it

```bash
mvn test
mvn spring-boot:run
```

Demo keys (override via `flagplatform.security.read-key` / `flagplatform.security.admin-key` in
a real deployment): `admin-key-456` (read + admin), `read-key-123` (read only).

```bash
curl -X PUT http://localhost:8080/api/flags/checkout \
  -H "X-Api-Key: admin-key-456" -H "Content-Type: application/json" \
  -d '{"enabled": true, "rolloutPercentage": 30, "tenantOverrides": {}}'

curl "http://localhost:8080/api/flags/checkout/evaluate?userId=user-42" \
  -H "X-Api-Key: read-key-123"
```

## Project layout

- `flags/` -- `FlagDefinition`, the atomic `FlagRepository`, and `FlagEvaluator` (tenant
  override, global toggle, deterministic percentage rollout).
- `api/` -- REST controller exposing evaluate and admin endpoints.
- `security/` -- API-key auth filter and the Spring Security chain (read vs admin roles).
- `observability/` -- trace ID filter; `logback-spring.xml` wires structured JSON logging.
- `client/` -- `FeatureFlagClient`, the resilient library other services would import, plus the
  `FlagTransport` abstraction and its HTTP implementation.
- `tests/` -- 17 tests covering evaluator correctness, repository concurrency, client resilience,
  and the full request flow through the controller.
