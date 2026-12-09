# Design Document — Study Service

**Technology**: Spring Boot 3.3, Java 21, Spring Data MongoDB, Spring WebClient, MapStruct  
**Exposes (via gateway)**. Every request needs the `X-User-Id` header.

| Endpoint | Success | Errors |
|---|---|---|
| `POST /api/v1/sessions` — body `{deckId}` | 201 session id + due cards; 200 with empty list and `message` if nothing is due | 400, 403 not your deck, 404 deck not found, 503 |
| `GET  /api/v1/sessions/{sessionId}` | 200 status, startedAt, completedAt, totalCards, avgQualityRating | 404, 403 |
| `POST /api/v1/sessions/{sessionId}/reviews` — body `{cardId, qualityRating 0-5}` | 201 new interval, ease factor, next review date, `sessionStatus` | 400, 403, 404, 409 not active / card not in session / already reviewed, 503 |
| `GET  /api/v1/sessions/{sessionId}/reviews` | 200 list of reviews, oldest first | 404, 403 |

**Calls to deck-card-service** (`DeckServiceClientService`, WebClient, connect timeout 2s, response timeout 5s):
- `GET /internal/decks/{deckId}/owner`
- `GET /internal/decks/{deckId}/due-cards?limit=50`
- `GET /internal/cards/{cardId}` — current SM-2 state of a card
- `PATCH /internal/cards/{cardId}/sm2` — save the new SM-2 state after a review

deck-card-service 404 becomes 404; 5xx, connection failures and timeouts become 503.

> The original design used OpenFeign. The service uses Spring WebClient (blocking calls) instead; the contracts are the same.

**Kafka produced topics** (planned, not implemented yet): `study.session.completed`, `card.reviewed`

**SM-2 variant**: quality 3–5 → `interval = max(1, round(interval × EF))`, EF updated and floored at 1.3; quality 0–2 → interval 1, EF unchanged. Next review date = today + interval. New cards default to EF 2.5, interval 0.

**Key components**:

| Component | Responsibility |
|---|---|
| `StudyServiceImpl` | Creates sessions, checks deck ownership, fetches up to 50 due cards, returns session state |
| `ReviewServiceImpl` | Validates the review, calls `Sm2Calculator`, PATCHes the card, saves the review, completes the session (ACTIVE → COMPLETED) when the last card is reviewed |
| `Sm2Calculator` | **Pure function**: computes new interval, ease factor and next review date from current state + quality rating |
| `SessionAccessGuard` | Loads a session and rejects other users (404 / 403) |
| `DeckServiceClientServiceImpl` | WebClient calls to deck-card-service and error mapping |
| `ReviewsEntity` unique index on `sessionId + cardId` | Backs up the duplicate-review check (409) when two requests arrive at once |

## Running locally

Requirements: Java 21, Maven, MongoDB on `localhost:27017`, deck-card-service on `localhost:8080`.

```
mvn spring-boot:run          # service on http://localhost:8082, Swagger UI at /swagger-ui.html
mvn test                     # unit tests, no database needed
docker compose up --build    # service + MongoDB; reaches deck-card-service on the host
```

| Environment variable | Default | Purpose |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/study_db` | Database; in Kubernetes comes from a Secret |
| `DECK_SERVICE_URL` | `http://localhost:8080` | deck-card-service base URL |
| `DECK_SERVICE_CONNECT_TIMEOUT_MS` / `DECK_SERVICE_RESPONSE_TIMEOUT_MS` | `2000` / `5000` | WebClient timeouts |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated browser origins allowed to call `/api/**` directly |

**Frontend:** `fc-frontend/` is the study UI (React + Vite, port 5174). See `fc-frontend/README.md`.

---

## This microservice is one of Flashcard app

## Overview

The Flashcard Service is a production-grade, domain-driven **microservices** system built on Spring Boot 3.3 / Java 21. It enables users to manage flashcard decks, conduct spaced-repetition study sessions, and track learning progress over time. The system is composed of six independently deployable services, each owning its own datastore, communicating via synchronous REST (OpenFeign) and asynchronous Apache Kafka events, and deployed to Kubernetes.

### Design Goals

- **Domain isolation**: each service owns its bounded context and data; no shared databases.
- **Full independence**: each service is a self-contained Maven project with its own `pom.xml`, its own Git repository, and its own CI/CD pipeline. There is no shared library, no common parent POM, and no shared code between services.
- **Correctness by specification**: SM-2 algorithm and all business rules are pure, testable functions.
- **Observable by default**: every service emits structured JSON logs, Prometheus metrics, and OpenTelemetry traces from day one.
- **Secure by default**: JWT RS256 validation and rate limiting at the API gateway; downstream services trust the injected `X-User-Id` header.
- **Cloud-agnostic**: Kubernetes manifests work on AWS EKS, GCP GKE, and Azure AKS without modification.

### No Shared Library Policy

Each of the six services is **fully independent**:

- Each service has its own `pom.xml` with `spring-boot-starter-parent` as its only parent.
- DTOs (e.g. `ApiResponse<T>`), exception classes (`ResourceNotFoundException`, etc.), Feign error decoders, Logback configuration, and MDC filters are **re-implemented inside each service** that needs them. This is intentional — shared libraries create hidden coupling between services and make independent deployability harder.
- Each service lives in its own **Git repository** with its own GitHub Actions workflow.
- Inter-service contracts (the shape of Feign client interfaces and Kafka event payloads) are documented in this design document and kept in sync through **API contract tests** (Spring Cloud Contract, optional) rather than shared code.

---

## Architecture

### High-Level Service Topology

```mermaid
graph TD
    Client([Client / Browser / Mobile])
    GW[api-gateway\nSpring Cloud Gateway]
    US[user-service\nMySQL 8]
    DCS[deck-card-service\nMongoDB]
    SS[study-service\nMongoDB]
    STS[stats-service\nMongoDB]
    BS[batch-service\nMongoDB + H2]
    K[(Apache Kafka)]

    Client -->|HTTPS| GW
    GW -->|/api/v1/auth/**| US
    GW -->|/api/v1/decks/**| DCS
    GW -->|/api/v1/sessions/**| SS
    GW -->|/api/v1/stats/**| STS
    GW -->|/api/v1/jobs/**| BS

    SS -->|Feign: due cards, SM-2 updates| DCS
    STS -->|Feign: card SM-2 state| DCS
    BS -->|Feign: read/write cards + create AI-generated cards| DCS

    SS -->|study.session.completed\ncard.reviewed| K
    STS -->|streak.updated| K
    BS -->|report.generated\nimport.job.completed\nimport.job.failed| K
    K -->|study.session.completed\ncard.reviewed| STS
    K -->|import.job.created| BS
```

## AI-Powered Card Generation

batch-service handles AI card generation from uploaded files. deck-card-service is not involved in file handling or AI calls — it only receives standard `POST /api/v1/decks/{deckId}/cards` calls from batch-service via Feign after cards are extracted.

**Flow:**
```
User uploads file (TXT, PDF, CSV, DOCX) → batch-service stores in S3
  → Kafka: import.job.created
    → batch-service consumer calls AI provider (OpenAI / AWS Bedrock)
      → for each valid {front, back} pair:
          POST /api/v1/decks/{deckId}/cards via Feign → deck-card-service
        → Kafka: import.job.completed (or import.job.failed)
```

**Supported formats:** TXT, PDF, CSV (`front,back` columns), DOCX  
**Max file size:** 10MB  
**Processing:** asynchronous — user gets immediate acknowledgement, cards appear when job completes

---

All six services implement an identical observability stack:

| Concern | Implementation |
|---|---|
| Structured logging | Logback + `logstash-logback-encoder`; JSON to stdout with fields: `timestamp`, `level`, `traceId`, `spanId`, `userId`, `service`, `message`, `context` |
| Metrics | Micrometer + Prometheus; `/actuator/prometheus` per service |
| Distributed tracing | OpenTelemetry Java Agent; W3C `traceparent` header propagated inbound HTTP → outbound Feign → Kafka headers → DB spans → AI provider calls |
| Service identity | `OTEL_SERVICE_NAME` env var set per service |

Trace propagation flow:

```
Client → api-gateway [W3C traceparent]
  → downstream service [X-B3/W3C forwarded by Gateway]
    → Feign call to deck-card-service [traceparent injected by OTel agent]
      → Kafka event [traceId in event payload + Kafka header]
        → consuming service [traceId extracted from header]
```

---

## Security Architecture

```mermaid
sequenceDiagram
    participant C as Client
    participant GW as api-gateway
    participant US as user-service
    participant DS as deck-card-service

    C->>GW: POST /api/v1/auth/login
    GW->>US: POST /api/v1/auth/login (no JWT check — public route)
    US-->>GW: 200 { jwt, refreshToken }
    GW-->>C: 200 { jwt, refreshToken }

    C->>GW: GET /api/v1/decks (Authorization: Bearer <jwt>)
    GW->>GW: Validate RS256 JWT
    GW->>GW: Rate limit check
    GW->>GW: HTML sanitisation
    GW->>DS: GET /api/v1/decks (X-User-Id: <userId>)
    DS->>DS: Extract ownerId from X-User-Id
    DS-->>GW: 200 { decks }
    GW-->>C: 200 { decks } + security headers
```

Key security decisions:

- **JWT validation is not duplicated** in downstream services. Services trust the `X-User-Id` header injected by the gateway.
- **BCrypt cost 12** used for password storage. Plaintext never stored or logged.
- **Refresh tokens** stored as SHA-256 hashes; plaintext never stored.
- **RS256** enforced at gateway; `alg` claim checked to prevent algorithm confusion attacks.
- **Parameterised queries only** in user-service (JPA/HQL); Spring Data MongoDB typed query objects in all MongoDB services.

---

## Kubernetes Deployment Architecture

```mermaid
graph TD
    Ingress[Kubernetes Ingress\nNGINX / Cloud ALB]
    GW_D[api-gateway\nDeployment + HPA]
    US_D[user-service\nDeployment + HPA]
    DCS_D[deck-card-service\nDeployment + HPA]
    SS_D[study-service\nDeployment + HPA]
    STS_D[stats-service\nDeployment + HPA]
    BS_D[batch-service\nDeployment + HPA]
    MySQL[(MySQL 8\nPersistentVolume)]
    Mongo[(MongoDB\nPersistentVolume)]
    KafkaC[(Apache Kafka\nStatefulSet / Managed)]

    Ingress --> GW_D
    GW_D --> US_D & DCS_D & SS_D & STS_D & BS_D
    US_D --> MySQL
    DCS_D & SS_D & STS_D & BS_D --> Mongo
    SS_D & STS_D & BS_D --> KafkaC
```

Each service Deployment includes:
- `livenessProbe`: `GET /actuator/health/liveness`, initialDelaySeconds: 30, periodSeconds: 10
- `readinessProbe`: `GET /actuator/health/readiness`, initialDelaySeconds: 20, periodSeconds: 5
- `terminationGracePeriodSeconds`: 35 (30s grace + 5s buffer)
- Secrets via `envFrom: secretRef` (DB creds, JWT keypair, Kafka creds)
- ConfigMaps for service URLs, topic names, non-sensitive config

---

## DevSecOps Pipeline

One GitHub Actions workflow **per service Git repository** (each service is independently built and deployed):

```
Trigger: push to main, PR to main (in each service's own repo)
│
├── 1. Compile (mvn compile)
├── 2. Unit Tests (mvn test) + JaCoCo coverage gate ≥ 80%
├── 3. Integration Tests (Testcontainers: MySQL/MongoDB + Kafka)
├── 4. SAST (SpotBugs)
├── 5. Dependency Scan (OWASP Dependency-Check)
├── 6. Secrets Detection (Gitleaks)
├── 7. Docker Build (multi-stage, tag: {git-sha}-{run-number})
├── 8. Container Image Scan (Trivy — fail on CRITICAL/HIGH)
└── 9. Kubernetes Deploy (kubectl apply + rollout status --timeout=120s)
     └── Auto-rollback if readiness/liveness probes fail within 120s
```

Secrets management:
- GitHub Actions encrypted secrets (configured per repo) → injected as env vars at runtime → mounted as Kubernetes Secrets
- Never written to Dockerfile, pipeline YAML, or container layers
- Each service repo configures only the secrets it needs (e.g. user-service needs `JWT_PRIVATE_KEY` and `MYSQL_PASSWORD`; deck-card-service needs only `MONGODB_URI`; batch-service needs `MONGODB_URI`, `AI_PROVIDER_API_KEY`, and `S3_BUCKET_NAME`)

---