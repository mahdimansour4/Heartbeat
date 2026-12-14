# CLAUDE.md — Heartbeat

> Open-source uptime monitoring and public status pages, built with Spring Boot.
> This is a **portfolio project**: code quality, tests, and clear architecture matter more than shipping features fast.

---

## 1. What this project is

Heartbeat lets users:
- Create **monitors** (HTTP(S), TCP, keyword, SSL expiry) that run every 30s / 1m / 5m.
- Check from **multiple regions** and only declare an outage when a quorum agrees.
- Get **incidents** opened/closed automatically, with a timeline.
- Receive **alerts** via email, Slack, Discord, and generic webhooks.
- Publish a **public status page** per project (uptime %, response-time charts, incident history).
- Manage everything through a **REST API** with API keys.

Target scale for the demo: **10,000 checks/minute on a single small VPS.**

---

## 2. Tech stack (do not change without asking)

| Concern | Choice |
|---|---|
| Language | Java 25 LTS (use virtual threads, records, sealed interfaces, pattern matching) |
| Framework | Spring Boot 4.2.x |
| Modularity | Spring Modulith 2.2.x (modular monolith) |
| Security | Spring Security, OAuth2 login (GitHub), JWT for the SPA, API keys for public API |
| Database | PostgreSQL 18 + TimescaleDB extension for check results |
| Migrations | Flyway |
| Persistence | Spring Data JPA for domain entities; JdbcClient for hot-path time-series writes/reads |
| Cache / locks | Redis (Redisson or Spring Data Redis) |
| Messaging | RabbitMQ (check results → incident engine → alert dispatcher) |
| HTTP checks | Apache HttpClient 5 on virtual threads (its DNS hook lets the SSRF guard vet every connection) |
| Observability | Micrometer + Prometheus + Grafana, structured JSON logs |
| Testing | JUnit 5, AssertJ, Mockito, Testcontainers, Spring Modulith tests; Vitest + React Testing Library for the frontend |
| API docs | springdoc-openapi |
| Frontend | React + TypeScript + Vite + Tailwind (in `/frontend`) |
| Build | Maven |
| Run | Docker Compose |
| CI | GitHub Actions |

---

## 3. Architecture

Modular monolith. Each module is a top-level package under `com.heartbeat` and only talks to other modules through their **public API package** or **application events**.

```
com.heartbeat
├── account/        users, orgs, membership, API keys
├── monitor/        monitor definitions, CRUD, validation
├── scheduler/      decides which checks are due, distributes work
├── checker/        executes checks (HTTP/TCP/keyword/SSL), emits CheckResult
├── incident/       consumes results, applies quorum logic, opens/closes incidents
├── alerting/       notification channels + dispatch with retries
├── statuspage/     public status pages, uptime aggregation
├── metrics/        time-series queries (response time, uptime %)
└── shared/         cross-cutting: errors, time, ids, security utils
```

### Check flow
1. `scheduler` ticks every second, selects due monitors (`next_check_at <= now()`), claims them with `FOR UPDATE SKIP LOCKED`, and publishes `CheckRequested`.
2. `checker` workers (virtual threads) run the check per region and publish `CheckCompleted` to RabbitMQ.
3. `checker` batches results into TimescaleDB.
4. `incident` evaluates quorum (e.g., 2 of 3 regions down) → publishes `IncidentOpened` / `IncidentResolved`.
5. `alerting` listens to incident events and dispatches to the configured channels, with exponential backoff and a dead-letter queue.

### Regions
For the demo, a "region" is a separate checker instance started with `HEARTBEAT_REGION=eu-west` (etc.). Locally, Docker Compose runs 3 checker containers.

---

## 4. Domain model (core)

- `Organization` (id, name, slug, plan)
- `User` (id, email, githubId) ↔ `Membership` (role: OWNER, ADMIN, MEMBER)
- `ApiKey` (id, orgId, hashedKey, prefix, lastUsedAt) — **store only a hash**
- `Monitor` (id, orgId, type, target, intervalSeconds, timeoutMs, regions, expectedStatus, keyword, enabled, nextCheckAt)
- `CheckResult` (time, monitorId, region, success, statusCode, responseTimeMs, error) — **Timescale hypertable**
- `Incident` (id, monitorId, startedAt, resolvedAt, cause) + `IncidentEvent` timeline
- `NotificationChannel` (id, orgId, type, config JSONB, enabled)
- `StatusPage` (id, orgId, slug, title, monitors[], customDomain?)

All IDs are UUIDv7. All timestamps are `Instant` / `timestamptz`, stored in UTC.

---

## 5. Coding conventions

- **Package by feature**, not by layer. Within a module: `api/` (public), `internal/` (everything else).
- Controllers are thin: validate → call application service → map to DTO.
- DTOs are Java `record`s. Never expose JPA entities from controllers.
- Use constructor injection only. No field `@Autowired`.
- Use `@Transactional` on application services, never on controllers.
- Errors: throw domain exceptions; map them in a single `@RestControllerAdvice` to RFC 7807 `ProblemDetail`.
- Validate input with Jakarta Bean Validation on request records.
- No `null` returns from public methods — use `Optional` or throw.
- Prefer `Clock` injection over `Instant.now()` so time is testable.
- Config goes in `@ConfigurationProperties` records, never in scattered `@Value`.
- Logging: SLF4J, parameterized messages, no secrets or full API keys in logs.
- Keep methods short; extract when a method needs a comment to explain *what* it does.

### Naming
- REST: `/api/v1/orgs/{orgId}/monitors`, plural nouns, kebab-case paths.
- Events: past tense (`MonitorCreated`, `CheckCompleted`, `IncidentOpened`).
- Flyway: `V{n}__short_description.sql`.

---

## 6. Testing rules

- Every new feature comes with tests. No PR without them.
- **Unit tests** for domain logic (quorum evaluation, uptime math, backoff).
- **Integration tests** with Testcontainers (Postgres/Timescale, Redis, RabbitMQ) — no H2.
- **Module tests** with `@ApplicationModuleTest` to verify module boundaries.
- Use `ApplicationModules.of(HeartbeatApplication.class).verify()` in a test so boundary violations fail CI.
- Use WireMock to simulate monitored endpoints (slow, 500s, timeouts, bad SSL).
- Test names: `methodOrBehavior_condition_expectedResult`.

---

## 7. Commands

```bash
# start infra (postgres, redis, rabbitmq, prometheus, grafana)
docker compose up -d

# run backend
./mvnw spring-boot:run

# run all tests
./mvnw verify

# run a single test class
./mvnw test -Dtest=QuorumEvaluatorTest

# frontend
cd frontend && npm install && npm run dev

# frontend tests
cd frontend && npm test

# full stack with 3 checker regions
docker compose --profile full up --build
```

---

## 8. Security requirements

- API keys: generate with `SecureRandom`, show once, store `SHA-256` hash + short prefix for lookup.
- Rate-limit public API and status pages (Bucket4j + Redis).
- **SSRF protection** on monitor targets: block private/loopback/link-local IP ranges and cloud metadata addresses (169.254.169.254) after DNS resolution. This is critical — test it.
- Webhook alerts are signed with HMAC-SHA256 (`X-Heartbeat-Signature` header).
- Tenant isolation: every query on org-owned data must filter by `orgId`. Add tests that try cross-org access and expect 404.

---

## 9. Roadmap (build in this order)

- [x] **M1 — Skeleton:** project setup, Docker Compose, Flyway, GitHub OAuth login, orgs, CI pipeline.
- [x] **M2 — Monitors:** CRUD for HTTP monitors, validation, SSRF guard.
- [x] **M3 — Checking:** scheduler + single-region checker, results in Timescale.
- [x] **M4 — Incidents:** quorum logic, multi-region checkers, incident timeline.
  - TODO: let each monitor choose its regions. For now every region checks every monitor.
- [ ] **M5 — Alerts:** email + Discord + Slack + webhook, retries, DLQ.
- [ ] **M6 — Status pages:** public page, uptime %, response-time charts.
- [ ] **M7 — Public API:** API keys, OpenAPI docs, rate limiting.
- [ ] **M8 — More check types:** TCP, keyword, SSL expiry.
- [ ] **M9 — Observability & load test:** Grafana dashboards, k6 load test, write-up of results.
- [ ] **M10 — Polish:** README with architecture diagram, demo deployment, self-hosted status page.

Work on **one milestone at a time**. Do not start the next until the current one has passing tests.

---

## 10. How Claude should work on this repo

- Before writing code for a non-trivial task, **propose a short plan** (files to touch, approach) and wait for approval.
- Stay inside the current milestone. If something out of scope comes up, note it as a TODO instead of building it.
- **Do not add new dependencies** without asking and explaining why.
- Respect module boundaries. If a change needs one module to reach into another's `internal/` package, stop and suggest an event or a public API instead.
- Always write or update tests along with code, and run `./mvnw verify` before saying a task is done.
- Write a Flyway migration for every schema change; never edit an applied migration.
- Keep explanations short. Explain *why* for design choices, especially concurrency, locking and security decisions — this is a learning/portfolio project and the reasoning matters.
- When a choice is a good interview talking point (virtual threads, SKIP LOCKED, quorum, idempotency), point it out briefly.