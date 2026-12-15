# GeoSnap Attendance — Backend API

A security-focused, offline-ready REST API for employee attendance tracking built with **Java 21**, **Spring Boot 4.1.1**, **PostgreSQL 17**, **Spring Data JPA**, **Spring Security (JWT + Rotating Refresh Tokens)**, and **Flyway**.

Designed as the backend for the **GeoSnap Attendance** Final Year Project (TFG) to serve an Android client that may record check-ins offline and synchronize them later.

---

## Key Engineering Highlights

- **Stateless JWT + Revocable Rotating Refresh Tokens:**
  - Short-lived `HS256` JWT access tokens (15 minutes) with fail-fast `JWT_SECRET` validation on startup (Base64, >= 32 bytes).
  - Long-lived opaque refresh tokens (7 days) stored **only as SHA-256 hashes** in PostgreSQL (`V3`), with **atomic single-use rotation**, **reuse/theft detection** (revokes all active sessions for the user on reuse), and idempotent logout (`204 No Content`).
  - BCrypt password hashing with timing-safe dummy verification and UTF-8 72-byte boundary validation.
- **Brute-Force Protection:** Sliding-window login rate limiting (`LoginRateLimiter`) per `IP + email` returning `429 Too Many Requests` before hitting the database or BCrypt.
- **Offline-First Idempotency:** Clients send a stable `clientRequestId` per check-in. Exact retries return the original record without duplicating rows; conflicting payloads for the same ID return `409 Conflict`, backed by a PostgreSQL `UNIQUE (company_id, client_request_id)` constraint.
- **Server-Side Geofencing, Anti-Fraud & Audit Trail:**
  - User identity is always extracted from the verified JWT `subject`, never trusted from request payloads.
  - Validates active user, active company, active membership, and active work location belonging to that company.
  - Computes distance using the **Haversine** formula and persists both valid (`201 Created`) and rejected attempts (`OUTSIDE_RADIUS`, `MOCK_LOCATION`, `INVALID_CAPTURE` -> `422 Unprocessable Entity`).
  - Records structured `JSONB` audit events (`GEOFENCE_CHECK`, `MOCK_LOCATION_CHECK`, `REAL_TIME_CAPTURE_CHECK`) in `attendance_audit_events` inside the same database transaction.
- **Multi-Tenant Role-Based Access Control (RBAC):**
  - Role-scoped admin and supervisor endpoints (`SUPERVISOR`, `COMPANY_ADMIN`, `SYSTEM_ADMIN`) enforcing strict company isolation (`403 Forbidden`) and preventing privilege escalation (only `SYSTEM_ADMIN` can assign `SYSTEM_ADMIN`).
- **Schema Governance & Developer Experience:**
  - Schema changes managed exclusively by **Flyway** (`V1`–`V3`) with `spring.jpa.hibernate.ddl-auto=validate`.
  - Uniform JSON error responses via `@RestControllerAdvice` (`GlobalExceptionHandler`).
  - Dev-only **OpenAPI 3 / Swagger UI** and an idempotent **`DevDataSeeder`** isolated behind `@Profile("dev")`.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language & Framework | Java 21, Spring Boot 4.1.1, Spring Web MVC |
| Security | Spring Security, OAuth2 Resource Server (Nimbus JWT), BCrypt |
| Persistence | PostgreSQL 17, Spring Data JPA / Hibernate (`validate`), `JdbcTemplate`, Flyway |
| API Documentation | `springdoc-openapi` 3.3.0 (OpenAPI 3 + Swagger UI, `dev` profile only) |
| Testing | JUnit 5, Mockito, Spring Boot Integration Tests (34 tests) |
| Infrastructure | Docker Compose (`compose.yaml`), Maven Wrapper (`mvnw`) |

---

## Architecture Overview

```text
Android Client / HTTP Client
  │
  ▼
SecurityFilterChain (Stateless JWT Verification, Public Auth Routes, Dev-Only Swagger)
  │
  ▼
Controllers (@RestController, @Valid DTOs, @AuthenticationPrincipal Jwt)
  │   └── GlobalExceptionHandler (@RestControllerAdvice -> ApiErrorResponse)
  ▼
Services (@Transactional Business Logic, GeofencingService, LoginRateLimiter)
  │
  ▼
Repositories (Spring Data JPA + JdbcTemplate for EXISTS/JOIN/JSONB queries)
  │
  ▼
PostgreSQL 17 (Flyway V1–V3: companies, users, company_memberships, work_locations,
               attendance_records, attendance_audit_events, refresh_tokens, ...)
```

---

## API Endpoints

### Authentication & Health

| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/v1/health` | Public | Basic health endpoint |
| `POST` | `/api/v1/auth/login` | Public | Authenticates user, returns `accessToken` (15m) + `refreshToken` (7d); `429` on rate limit |
| `POST` | `/api/v1/auth/refresh` | Public | Rotates `refreshToken` and issues a new token pair; revokes all sessions on token reuse |
| `POST` | `/api/v1/auth/logout` | Public | Revokes the provided `refreshToken` (`204 No Content`) |

### Employee Endpoints (Requires `Authorization: Bearer <accessToken>`)

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/work-locations` | Lists active work locations across active companies/memberships for the authenticated user |
| `POST` | `/api/v1/attendance` | Records an attendance check-in/out (`201` for `VALID`, `422` for `OUTSIDE_RADIUS` / `MOCK_LOCATION` / `INVALID_CAPTURE`, `409` on idempotency conflict) |
| `GET` | `/api/v1/attendance?companyId=...&page=0&size=20` | Paginated attendance history for the authenticated user (`size` capped at 100) |

### Administration & Supervision Endpoints (Requires Role in Target Company)

| Method | Path | Allowed Roles | Description |
|---|---|---|---|
| `POST` | `/api/v1/admin/companies/{companyId}/work-locations` | `COMPANY_ADMIN`, `SYSTEM_ADMIN` | Creates a new geofenced work location (`201 Created`) |
| `POST` | `/api/v1/admin/companies/{companyId}/employees` | `COMPANY_ADMIN`, `SYSTEM_ADMIN` | Provisions a new user (BCrypt) + company membership (`201 Created`, `409` on duplicate email) |
| `GET` | `/api/v1/admin/companies/{companyId}/attendance` | `SUPERVISOR`, `COMPANY_ADMIN`, `SYSTEM_ADMIN` | Paginated company-wide attendance log with optional `?status=` filter |

---

## Local Setup & Running

### 1. Prerequisites
- Java 21+
- Docker Desktop (for PostgreSQL 17)

### 2. Configure local `.env`
Create a `.env` file in the project root (never commit `.env` to Git):

```properties
POSTGRES_DB=db_geosnap_backend
POSTGRES_USER=your_local_db_user
POSTGRES_PASSWORD=your_local_db_password
JWT_SECRET=<base64-encoded-32-byte-secret>
```

Generate a valid 32-byte Base64 `JWT_SECRET` with:
```bash
openssl rand -base64 32
```

### 3. Start PostgreSQL
```bash
docker compose up -d
```

### 4. Run the Application (`dev` profile)
```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

When running with the `dev` profile:
- **Flyway** applies migrations `V1`, `V2`, and `V3` automatically.
- **`DevDataSeeder`** idempotently seeds a demo company (`GeoSnap Demo S.L.`), an office (`Oficina Central Demo`), an employee (`dev@geosnap.local` / `Dev1234!`), and an admin (`admin@geosnap.local` / `Admin1234!`), logging the generated IDs at startup.
- **Swagger UI** is enabled at: `http://localhost:8080/swagger-ui/index.html` (disabled by default outside `dev`).
- Ready-to-run IntelliJ HTTP Client smoke tests are available in [`http/geosnap-dev.http`](http/geosnap-dev.http).

### 5. Run the Test Suite
With PostgreSQL running:
```powershell
.\mvnw.cmd test
```
Runs 34 unit and integration tests covering Flyway/Hibernate validation, geofencing, DTO validation, rate limiting, refresh-token rotation and theft detection, anti-fraud rules, audit trail recording, RBAC, and global error handling.

---

## Security Notes & Roadmap

- **Client-supplied telemetry:** `occurredAt`, GPS coordinates, `mockLocationDetected`, and `cameraCaptureValid` originate from the mobile device and cannot be treated as cryptographic proof on their own; the server records its own `recordedAt` timestamp and stores full audit trails for review.
- **Schema prepared for next phases (`V2`):** Tables for registered `devices`, S3-backed `attendance_evidences`, and `sync_events` are already provisioned in Flyway `V2`.
- **Production hardening roadmap:** Move `LoginRateLimiter` state to Redis for multi-instance deployments, enforce HTTPS and strict CORS policies, add Android Play Integrity attestation, and implement presigned S3 evidence uploads.
