<p align="center">
  <img src="docs/chroner-logo.svg" width="96" alt="Chroner logo" />
</p>

<h1 align="center">Chroner</h1>

<p align="center">
  <strong>Scheduled work, without the guesswork.</strong><br />
  A multi-tenant cron and HTTP job scheduler with durable MySQL jobs, retries,
  a dead letter queue, run history, a web console, and a native desktop client.
</p>

<p align="center">
  <img alt="Java 17" src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white" />
  <img alt="MySQL 8" src="https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white" />
  <img alt="React 18" src="https://img.shields.io/badge/React-18-61DAFB?logo=react&logoColor=black" />
  <img alt="Docker Compose" src="https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white" />
  <img alt="No broker" src="https://img.shields.io/badge/queue-MySQL%20table-6366F1" />
</p>

<p align="center">
  <a href="#run-it">Quick start</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#trigger-model">Triggers</a> ·
  <a href="#step-model">Steps</a> ·
  <a href="#api-at-a-glance">API</a> ·
  <a href="#configuration">Configuration</a> ·
  <a href="#testing">Testing</a>
</p>

---

## Why Chroner

Most schedulers are either a cron daemon with no durability or a broker that
needs a second system to keep state. Chroner takes a third path:

> **The `jobs` table is the queue.** Saving a job is one MySQL write. There is
> no Kafka, RabbitMQ, or Redis to disagree with the database.

Executors claim rows with `FOR UPDATE SKIP LOCKED`, commit before making an HTTP
call, and save the result under a fencing guard. A dead executor cannot corrupt
a job that was reclaimed by another worker.

```text
          trigger
             │
             ▼
   tasks ──► jobs ──► executor ──► step
                        │
                        ├──► retry with backoff
                        └──► dead letter queue
```

## Feature highlights

| Area | What you get |
|---|---|
| **Durability** | Jobs are persisted before execution; history is written before the hot row is deleted |
| **Triggers** | Cron/one-shot, signed webhook, manual run, after-task chaining |
| **Native steps** | HTTP, delay, condition, read-only SQL, and shell (SQL/shell gated) |
| **Retries** | Exponential backoff, per-attempt timeout, DLQ with manual retry |
| **Priorities** | Critical / high / normal / low with an anti-starvation lane |
| **Multi-tenancy** | Tenant comes from the JWT `sub`; claim batches are shared fairly |
| **Security** | AES-256-GCM secrets, PBKDF2 users, SSRF guard, no secret output |
| **Interfaces** | REST API, CLI, React console, and a Java Swing desktop client |
| **Observability** | Run timeline with attempt, HTTP status, output, error, and retry |

## Architecture

```mermaid
flowchart LR
  WEB[React console] --> API[JDK HttpServer :8080]
  GUI[Swing client] --> API
  CLI[CLI] --> API

  API --> DB[(MySQL)]
  SCHED[Scheduler] --> DB
  EXEC[Executors] --> DB
  REC[Reconciler] --> DB
  AFTER[After-task loop] --> DB
  ARCH[Archiver] --> DB

  EXEC --> RUNNER[Step runner]
  RUNNER --> HTTP[HTTP endpoint]
  RUNNER --> DELAY[Delay]
  RUNNER --> COND[Condition]
  RUNNER --> SQL[SQL · gated]
  RUNNER --> SHELL[Shell · gated]

  ARCH --> HIST[(job_history)]
```

One JVM can run every role (`all`), or one role at a time:

```text
all · task-api · job-api · scheduler · executor · reconciler
after-task · archiver · echo · gui · cli
```

## Run it

There are two supported ways to use Chroner:

| Option | Best for | Runs where |
|---|---|---|
| **A. Docker + browser** | quickest full stack | MySQL, API, React console in Docker |
| **B. Docker backend + native GUI** | desktop use | backend in Docker, Swing window on the host |

The native GUI is a desktop client. Do **not** try to run `gui` inside the app
container; it needs a display and connects to the API over HTTP.

### Option A — Docker + web console

Requirements: Docker with Compose v2.

```bash
cp .env.example .env
docker compose up -d --build
```

Check the stack:

```bash
docker compose ps
docker compose logs -f app echo
```

Open **http://localhost:8080** and sign in:

```text
Tenant:   acme
Username: admin
Password: admin123
```

What is exposed:

| Service | Address |
|---|---|
| React console + task/job API | `http://localhost:8080` |
| Separate job API | `http://localhost:8081` |
| Echo demo target | `http://localhost:8083` |
| MySQL | `localhost:3306` |

The demo user is seeded by `deploy/mysql/schema.sql`. Change the password before
sharing a deployment.

Stop without losing data:

```bash
docker compose down
```

Stop and wipe the database:

```bash
docker compose down -v
```

### Option B — Native Swing GUI

Requirements: the Docker backend from Option A, plus Java 17 and Maven on the
host.

1. Start the backend:

```bash
cp .env.example .env        # first time only
docker compose up -d --build
```

2. Build and open the desktop client:

```bash
mvn package
java -jar target/chroner-1.0.jar gui
```

The GUI defaults to `http://localhost:8080`. Point it at another API with:

```bash
CHRONER_API=http://localhost:8080 java -jar target/chroner-1.0.jar gui
```

The login window is pre-filled with:

```text
Tenant:   acme
Username: admin
Password: admin123
```

The GUI supports task listing, create, manual run, pause/resume/delete, run
history, DLQ retry, and logout.

If the window does not appear on Linux, check that a desktop display is
available and launch explicitly:

```bash
DISPLAY=:0 java -jar target/chroner-1.0.jar gui
```

### Local backend instead of Docker

For a fully local backend, start a MySQL instance with
`deploy/mysql/schema.sql`, export `MYSQL_URL`, `MYSQL_USER`, `MYSQL_PASSWORD`,
`SECRETS_KEY`, and `JWT_SECRET`, then run:

```bash
java -jar target/chroner-1.0.jar all
```

The GUI can connect to that local API in the same way.

### CLI

```bash
export JWT_SECRET=dev-only-jwt-secret-change-me
export CHRONER_TOKEN=$(java -jar target/chroner-1.0.jar cli token acme)

java -jar target/chroner-1.0.jar cli task create \
  -name hello -url http://echo/hello -priority critical

java -jar target/chroner-1.0.jar cli task list
java -jar target/chroner-1.0.jar cli job dlq
```

### Demo endpoint

The Compose stack includes an echo target:

| Path | Behaviour |
|---|---|
| `/hello` | 200 `ok` |
| `/flaky` | 503 on attempt 1, 200 on attempt 2 |
| `/fail` | always 500; useful for the DLQ |
| `/slow?ms=3000` | waits, then returns 200 |

From inside the Compose network use `http://echo/...`; from the host use
`http://localhost:8083/...`.

## Trigger model

A task has a `trigger_type`:

| Trigger | Starts when | Entry point |
|---|---|---|
| `cron` | now, once, or a five-field cron expression | scheduler |
| `webhook` | a signed inbound request arrives | `POST /hooks/{id}` |
| `manual` | someone asks for a run | `POST /tasks/{id}/run` |
| `after_task` | its parent job succeeds | after-task loop |

### Signed webhooks

1. Create a task with `"trigger_type": "webhook"`.
2. Read `GET /tasks/{id}/webhook`.
3. Sign the **raw body** with HMAC-SHA256.
4. Send `X-Chroner-Signature: sha256=<hex>`.

```bash
BODY='{"event":"push"}'
SIG=$(printf '%s' "$BODY" | openssl dgst -sha256 -hmac "$SECRET" -hex | sed 's/^.* //')
curl -X POST http://localhost:8080/hooks/TASK_ID \
  -H "X-Chroner-Signature: sha256=$SIG" \
  -H 'Content-Type: application/json' \
  -d "$BODY"
```

The webhook secret is derived from `SECRETS_KEY`; it is not stored separately.
The endpoint returns `202` with the new job id.

`after_task` is linear chaining. The unique `(task_id, parent_job_id)` key makes
fan-out idempotent, and `successors_enqueued` prevents repeated scans.

## Step model

| Step | Config | Execution |
|---|---|---|
| `http` | the normal `request` object | calls the endpoint |
| `delay` | `{"delay_ms": 5000}` | bounded sleep |
| `condition` | `{"path": "status", "equals": "ok"}` | checks the webhook payload |
| `sql` | `{"sql": "SELECT ..."}` | read-only query; disabled by default |
| `shell` | `{"command": "..."}` | `sh -c`; disabled by default |

SQL and shell are **trusted-deployment features**, not tenant-isolated sandboxes.
Enable them explicitly:

```env
EXECUTOR_ALLOW_SQL_STEPS=true
EXECUTOR_ALLOW_SHELL_STEPS=true
```

## API at a glance

All routes except `GET /healthz`, `POST /auth/login`, and signed webhook routes
require `Authorization: Bearer <HS256 JWT>`. The tenant is the JWT `sub` claim.

| Method and path | Purpose |
|---|---|
| `POST /auth/login` | exchange tenant credentials for a JWT |
| `POST /tasks` | create; optional `Idempotency-Key` |
| `GET /tasks` · `GET /tasks/{id}` | list / detail |
| `PUT /tasks/{id}` | replace; supports `preserve_secrets` |
| `POST /tasks/{id}/run` | manual run |
| `POST /tasks/{id}/pause` · `resume` | toggle scheduling |
| `DELETE /tasks/{id}` | soft delete |
| `GET /tasks/{id}/webhook` | webhook URL + derived secret |
| `GET /tasks/{id}/jobs?limit=n` | merged run history |
| `POST /hooks/{id}` | signed public webhook |
| `GET /jobs/{id}` | job status |
| `POST /jobs/{id}/retry` | retry a dead job |
| `GET /dlq` | dead letter queue |

Minimal HTTP task:

```json
{
  "name": "daily-report",
  "trigger_type": "cron",
  "cron": "0 9 * * *",
  "timezone": "Europe/Madrid",
  "priority": "high",
  "step_type": "http",
  "request": {
    "method": "POST",
    "url": "https://api.example.com/run",
    "headers": {"Authorization": "Bearer ..."},
    "body": "{}"
  },
  "timeout_ms": 10000,
  "retry": {"max_attempts": 3, "backoff_ms": 1000}
}
```

A delay step:

```json
{
  "name": "cool-down",
  "trigger_type": "cron",
  "step_type": "delay",
  "step_config": {"delay_ms": 5000},
  "timeout_ms": 10000,
  "retry": {"max_attempts": 1, "backoff_ms": 500}
}
```

An after-task child:

```json
{
  "name": "notify",
  "trigger_type": "after_task",
  "after_task_id": "PARENT_TASK_ID",
  "step_type": "http",
  "request": {"method": "POST", "url": "https://api.example.com/notify"},
  "timeout_ms": 10000,
  "retry": {"max_attempts": 3, "backoff_ms": 1000}
}
```

Editing with `preserve_secrets: true` keeps stored headers/body when the
incoming request has neither. Existing jobs are never changed.

The full API, state machine, SQL, and design decisions are in
[`impl.md`](impl.md).

## Configuration

Core variables:

| Variable | Default | Purpose |
|---|---|---|
| `MYSQL_URL` | `jdbc:mysql://localhost:3306/chroner?...` | MySQL connection |
| `MYSQL_USER` · `MYSQL_PASSWORD` | `chroner` · `chroner-dev-only` | database credentials |
| `SECRETS_KEY` | required; base64 32 bytes | AES-GCM, webhook derivation |
| `JWT_SECRET` | required | HS256 API/login tokens |
| `AUTH_TOKEN_TTL_SECONDS` | `86400` | login lifetime |
| `TASK_API_PORT` · `JOB_API_PORT` | `8080` · `8081` | APIs |
| `WEB_ROOT` | `frontend/dist` | React build |
| `EXECUTOR_WORKERS` · `EXECUTOR_POLL_MS` | `64` · `500` | executor capacity |
| `EXECUTOR_ALLOW_CIDRS` | empty | SSRF dev allowlist |
| `EXECUTOR_ALLOW_SQL_STEPS` | `false` | SQL step gate |
| `EXECUTOR_ALLOW_SHELL_STEPS` | `false` | shell step gate |
| `CHRONER_API` | `http://localhost:8080` | Swing client base URL |

<details>
<summary><strong>Full scheduler, executor, and archiver settings</strong></summary>

| Variable | Default |
|---|---|
| `SCHEDULER_INTERVAL_MS` | `5000` |
| `SCHEDULER_LOOKAHEAD_MS` | `30000` |
| `SCHEDULER_BATCH` | `500` |
| `RECONCILER_INTERVAL_MS` | `5000` |
| `RECONCILER_BATCH` | `1000` |
| `ARCHIVER_INTERVAL_MS` | `10000` |
| `ARCHIVER_BATCH` | `500` |
| `ARCHIVE_SUCCEEDED_AFTER_MINUTES` | `60` |
| `ARCHIVE_DEAD_AFTER_HOURS` | `336` |
| `HISTORY_TTL_DAYS` | `30` |
| `ECHO_PORT` | `8083` (`80` in Compose) |

</details>

## Testing

```bash
mvn test
```

Unit tests need no database. They cover task validation, trigger/step config,
cron and timezone/DST handling, retry state, backoff, fair tenant picking, JWT,
webhook HMAC, SSRF ranges, AES-GCM, password hashing, and step dispatch.

MySQL integration tests:

```bash
RUN_DB_TESTS=1 \
MYSQL_URL='jdbc:mysql://localhost:3306/chroner_test?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true' \
MYSQL_USER=chroner MYSQL_PASSWORD=chroner-dev-only \
SECRETS_KEY='ZGV2LW9ubHktc2VjcmV0cy1rZXktMzItYnl0ZXMhISE=' \
mvn test
```

They cover idempotent creation, claim/fencing/archive, concurrent claims, lease
expiry, secret preservation during edits, manual runs, signed webhooks, and
after-task fan-out.

Frontend:

```bash
cd frontend
npm run build
```

## Project layout

```text
pom.xml
Dockerfile
docker-compose.yml
deploy/mysql/schema.sql          tables, indexes, demo user
src/main/java/com/example/chroner/
  Main.java                      modes and wiring
  config/Config.java             environment configuration
  domain/                        tasks, jobs, triggers, steps, cron, backoff
  db/                            JDBC stores, users, AES-GCM, history
  services/                      task/job/auth/webhook services, step runner, loops
  security/                      JWT, webhook HMAC
  http/                          JSON API, router, static web UI
  cli/                           terminal client
  gui/                           Swing desktop client
src/test/java/com/example/chroner/
frontend/
  src/pages/                     login, overview, tasks, create/edit, detail, DLQ
  src/components/                shell, timeline, badges, icons
```

## Guarantees and limits

- **Accepted tasks are durable.** The API responds after the database commit.
- **At-least-once delivery.** A timeout may still have reached the endpoint; the
  stable `Idempotency-Key` lets the receiver deduplicate.
- **Late writes cannot corrupt a job.** Every result write is guarded by
  `id + status = 'running' + worker_id + attempt`.
- **No silent drops.** Failures end in `pending` or `dead`.
- **Low priority does not starve.** Claim batches include an oldest-due lane.
- **Secrets stay secret.** Headers/body are excluded from JSON, logs, and
  history.
- **SSL/SSRF caveat.** Java's built-in HTTP client has no dialer hook; the SSRF
  check runs immediately before the request and the DNS-rebinding limitation is
  documented in `impl.md`.
- **After-task is linear.** A full workflow DAG is the next evolution.
- **SQL/shell are gated.** Enable only for trusted tenants.

## Stop or reset

```bash
docker compose down       # stop, keep the database volume
docker compose down -v    # stop and wipe local data
```

## Documentation

- [`impl.md`](impl.md) — detailed design, data model, API, security, decisions
- [`AGENTS.md`](AGENTS.md) — repository conventions and rules

<p align="center">
  <sub>Built with the JDK HttpServer, MySQL, React, and Java Swing.</sub>
</p>
