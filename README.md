# FeedConnect

FeedConnect is a surplus food redistribution platform that connects food providers with animal NGOs, individual feeders, and delivery partners. It coordinates the end-to-end workflow from listing publication and deterministic matching through transactional reservation, OTP-verified pickup and delivery, utilization reporting, and administrative oversight.

## Problem Statement

Food providers such as hostels, PGs, mess facilities, restaurants, and canteens regularly discard surplus food, while animal shelters, NGOs, and individual feeders struggle to source reliable supplies. Informal coordination lacks transparency around food disclosures, recipient capacity, custody handoffs, and delivery outcomes.

## Proposed Solution

FeedConnect provides a structured, role-based web application backed by a Spring Boot REST API and PostgreSQL database:

- Verified providers publish time-bounded surplus food listings with ingredient, storage, quantity, unit, and suitability disclosure labels.
- Verified recipients declare animal-category and food requirements, available capacity, and location to discover matching listings ordered by distance.
- Provider acceptance atomically reserves stock against recipient capacity and creates a delivery assignment without double allocation.
- Verified delivery partners claim assignments, complete OTP-verified pickup and delivery handoffs, and hand control to recipients to record utilization outcomes.
- Administrators review profile verifications, monitor platform metrics and workflows, reassign pre-pickup deliveries, and filter append-only audit logs.

> Food safety decisions require qualified animal welfare or veterinary review. Not all leftover food is suitable for animals.

## Live Demo

- Frontend: https://feed-connect-alpha.vercel.app
- Backend API: https://feedconnect.onrender.com
- Source code: https://github.com/Sarthak07M/FeedConnect

## Key Features

- **Authentication and RBAC:** Email/password registration and login with BCrypt hashing, short-lived HS256 access tokens, rotating SHA-256-hashed refresh tokens, live account status/role validation on protected requests, and IP-based login throttling.
- **Profiles and Verification:** Shared contact/location details with role-specific profile forms, computed profile completion, optional map-based coordinate selection, admin verification queue with mandatory rejection reasons, and account activation/deactivation.
- **Food Listings and Expiration:** Provider-owned draft creation, editing, publishing, and withdrawal with disclosure checklists, pickup deadlines, lifecycle event history, and scheduled expiration.
- **Recipient Requirements and Discovery:** Exact-label animal-category and food-requirement records with unit-scoped capacity, availability toggles, haversine distance-ordered discovery, and approximate pickup coordinates on OpenStreetMap.
- **Deterministic Matching and Allocation:** Exact normalized label/unit filtering with distance, deadline, and ID ordering. Requests do not reserve stock until provider acceptance, which uses pessimistic row locks to prevent over-allocation.
- **Delivery Coordination:** Single-active-assignment enforcement per partner, privacy-aware address disclosure (hidden until assignment acceptance), rejection/failure handling, and admin pre-pickup reassignment.
- **OTP-Verified Handoffs and Utilization:** Purpose-bound, 6-digit, HMAC-SHA256-digested OTPs for pickup and delivery (10-minute expiry, 5 failed attempts limit, 5 issuances per assignment/purpose per hour, single-use) plus recipient utilization reporting (`UTILIZED`, `PARTIALLY_UTILIZED`, or `UNSUITABLE`).
- **Audit Logging:** Append-only `feedconnect.audit_events` table populated directly and via PostgreSQL triggers, protected by triggers rejecting updates and deletes.
- **In-App Notifications:** Transactionally persisted workflow notifications with unread counts, mark-as-read actions, and periodic frontend polling.
- **Admin Dashboard:** Live platform counts, unit-grouped donated/delivered/utilized/expired metrics (no cross-unit conversion), and searchable, paginated monitoring of listings, allocations, deliveries, and audit events.

## User Roles

| Role | Capabilities |
| --- | --- |
| `FOOD_PROVIDER` | Manage provider profile, create/publish/withdraw listings, view match candidates, accept/reject incoming requests, and issue pickup OTPs. |
| `ANIMAL_NGO` | Manage organization profile and requirements, discover nearby listings, request/cancel food, issue delivery OTPs, and report utilization. |
| `INDIVIDUAL_FEEDER` | Same workflow capabilities as `ANIMAL_NGO` without an organization name requirement. |
| `DELIVERY_PARTNER` | Manage partner profile and availability, view/accept open assignments, view assigned addresses/coordinates, confirm OTP-verified pickup and delivery, reject, or report failure. |
| `ADMIN` | Review pending profiles, verify/reject users, activate/deactivate accounts, monitor dashboard metrics and workflows, reassign pre-pickup deliveries, and filter audit events. Self-registration is disabled for this role. |

## Technology Stack

- **Backend:** Java 21, Spring Boot 4.2.0, Spring Security, Spring OAuth2 Resource Server (JWT), Spring Data JPA / Hibernate, Bean Validation, Spring Boot Actuator, Maven Wrapper
- **Frontend:** React 19.3.1, Vite 8.4.3, React Router 7.18.7, Tailwind CSS 4.3.5, Leaflet 1.9.4, React Leaflet 5.0.0, Oxlint 1.97.0
- **Database:** PostgreSQL 17 (`postgres:17-alpine` locally, Neon in production), Flyway migrations (`feedconnect` schema)
- **Deployment & CI:** Vercel (frontend), Render (backend Docker container), Neon (PostgreSQL), GitHub Actions (`.github/workflows/ci.yml`)

## System Architecture

FeedConnect is structured as a modular monolith with a React SPA communicating with a stateless Spring Boot REST API over HTTPS. PostgreSQL is the single source of truth for workflow state, concurrency control, notifications, and audit history.

```mermaid
flowchart LR
    U[Provider / Recipient / Partner / Admin] --> FE[React + Vite SPA]
    FE -->|REST / JWT Bearer| API[Spring Boot API]
    API --> DB[(PostgreSQL)]
    FE -->|Tile requests| OSM[OpenStreetMap]
```

Backend modules follow strict controller, service, repository, entity, and DTO separation across `admin`, `auth`, `config`, `delivery`, `exception`, `food`, `health`, `notifications`, `recipients`, and `users`. For schema relationships, locking order, and concurrency details, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Application Workflow

1. Users register (non-admin roles), complete their profile, and wait for administrator verification.
2. Verified food providers create listing drafts with ingredients, storage details, quantity/unit, pickup deadline, and suitability labels, then publish them.
3. Verified recipients configure animal-category and food requirements, unit-scoped capacity, and availability.
4. Recipients discover eligible listings ordered by haversine distance and submit requests (no stock is reserved yet).
5. Providers accept or reject requests. Acceptance atomically reserves stock, reduces recipient capacity, and creates an open delivery assignment.
6. An available, verified delivery partner accepts the assignment, gaining access to exact pickup and destination addresses/coordinates.
7. The provider issues a pickup OTP; the delivery partner confirms pickup using the code.
8. The recipient issues a delivery OTP; the delivery partner confirms delivery with quantity delivered and optional notes.
9. The recipient records the utilization outcome (`UTILIZED`, `PARTIALLY_UTILIZED`, or `UNSUITABLE`).
10. Domain events, append-only audit rows, and in-app notifications are persisted throughout the workflow.

## Project Structure

```text
.
├── backend/
│   ├── Dockerfile                     # Multi-stage Java 21 build/runtime image
│   ├── mvnw / mvnw.cmd                # Maven Wrapper
│   ├── pom.xml                        # Backend dependencies and build config
│   └── src/
│       ├── main/java/com/feedconnect/backend/
│       │   ├── admin/                 # Dashboard metrics, monitoring, audit filters
│       │   ├── auth/                  # Registration, login, JWT rotation, throttling
│       │   ├── config/                # Security, JWT, CORS, clock, dev bootstrap
│       │   ├── delivery/              # Assignments, availability, OTP, utilization, audit
│       │   ├── exception/             # Global exception handling and error DTOs
│       │   ├── food/                  # Listings, eligibility, discovery, matching, requests
│       │   ├── health/                # API health endpoint
│       │   ├── notifications/         # Persistent in-app notifications
│       │   ├── recipients/            # Requirements and haversine distance helper
│       │   └── users/                 # Accounts, profiles, verification, account status
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── application-development.yml
│       │   └── db/migration/          # Flyway SQL migrations
│       └── test/                      # Unit and PostgreSQL integration tests
├── frontend/
│   ├── index.html
│   ├── package.json / package-lock.json
│   ├── vite.config.js
│   └── src/
│       ├── admin/                     # Admin dashboard UI
│       ├── auth/                      # Auth context, provider, and hook
│       ├── delivery/                  # Partner workspace and admin oversight UI
│       ├── food/                      # Provider listings and request inbox UI
│       ├── maps/                      # Leaflet/OpenStreetMap display and picker
│       ├── notifications/             # Notification center widget
│       ├── profiles/                  # Profile editor and admin verification UI
│       └── recipients/                # Requirements, discovery, and request UI
├── docs/
│   └── ARCHITECTURE.md                # ER diagram, locking order, and design notes
├── .github/workflows/ci.yml           # Backend tests, frontend build, and lint
├── .env.example                       # Environment variable template
└── compose.yaml                       # Local PostgreSQL 17 service
```

## Local Installation and Setup

### Prerequisites

- Java 21
- Node.js 22 and npm
- Docker and Docker Compose

### Steps

1. Clone the repository:

   ```bash
   git clone https://github.com/Sarthak07M/FeedConnect.git
   cd FeedConnect
   ```

2. Create a local environment file from the template and replace the placeholder secrets:

   ```bash
   cp .env.example .env
   ```

   Generate distinct random Base64 secrets (at least 32 decoded bytes each) for `JWT_SECRET_BASE64` and `OTP_HMAC_SECRET_BASE64`.

3. Start PostgreSQL (exposed locally on `127.0.0.1:5433`, mapped to container port `5432`):

   ```bash
   docker compose up -d
   ```

4. Start the backend from `backend/` using the `development` profile (required to enable provisional listing disclosure checks locally):

   ```bash
   cd backend
   # macOS/Linux
   SPRING_PROFILES_ACTIVE=development ./mvnw spring-boot:run
   # Windows PowerShell
   $env:SPRING_PROFILES_ACTIVE="development"; .\mvnw.cmd spring-boot:run
   ```

5. Start the frontend from `frontend/`:

   ```bash
   cd frontend
   npm ci
   npm run dev
   ```

The backend runs on `http://localhost:8080`, the frontend on `http://127.0.0.1:5173`, and health checks are available at `/api/v1/health` and `/actuator/health`.

### Running Tests and Checks

```bash
# Backend tests (requires a running PostgreSQL instance configured in env vars)
cd backend && ./mvnw --batch-mode test

# Frontend lint and production build
cd frontend && npm run lint && npm run build
```

## Environment Variable Configuration

Copy `.env.example` to `.env` for local development. Never commit real secrets.

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `POSTGRES_DB` | Yes | — | Database name used by Docker Compose |
| `POSTGRES_USER` | Yes | — | Database username |
| `POSTGRES_PASSWORD` | Yes | — | Database password |
| `DATABASE_URL` | Yes | — | JDBC connection string (e.g., `jdbc:postgresql://localhost:5433/feedconnect`) |
| `SERVER_PORT` | No | `8080` | Backend HTTP port |
| `CORS_ALLOWED_ORIGIN` | No | `http://localhost:5173` | Allowed frontend origin for `/api/**` |
| `JWT_SECRET_BASE64` | Yes | — | Base64-encoded HS256 signing key (minimum 32 decoded bytes) |
| `JWT_ISSUER` | No | `feedconnect` | Expected JWT issuer claim |
| `JWT_ACCESS_TOKEN_TTL` | No | `PT15M` | ISO-8601 duration for access tokens |
| `JWT_REFRESH_TOKEN_TTL` | No | `P30D` | ISO-8601 duration for refresh tokens |
| `OTP_HMAC_SECRET_BASE64` | Yes (prod) | Falls back to `JWT_SECRET_BASE64` in dev only | Distinct Base64-encoded HMAC-SHA256 secret for OTP digests (minimum 32 decoded bytes) |
| `FOOD_EXPIRATION_DELAY_MS` | No | `60000` | Interval in milliseconds for the expiration scheduler |
| `FOOD_SAFETY_POLICY_MODE` | No | `disabled` | `disabled` or `development-provisional` (restricted to `development` profile) |
| `FOOD_SAFETY_REQUIRE_INGREDIENT_DISCLOSURE` | No | `true` | Require ingredient disclosure under provisional mode |
| `FOOD_SAFETY_REQUIRE_STORAGE_DISCLOSURE` | No | `true` | Require storage disclosure under provisional mode |
| `VITE_API_BASE_URL` | No | `http://localhost:8080` | Backend base URL exposed to the Vite frontend |
| `FEEDCONNECT_DEV_ADMIN_BOOTSTRAP_ENABLED` | No | `false` | Dev-only flag to create an initial admin account |
| `FEEDCONNECT_DEV_ADMIN_BOOTSTRAP_EMAIL` | Conditional | — | Admin email used when dev bootstrap is enabled |
| `FEEDCONNECT_DEV_ADMIN_BOOTSTRAP_PASSWORD` | Conditional | — | Admin password (20+ chars, max 72 UTF-8 bytes) used when dev bootstrap is enabled |

## API Overview

All REST endpoints are versioned under `/api/v1` (except `/actuator/health`). Collection endpoints are paginated with a maximum page size of 50 where capped.

### Health and Authentication

- `GET /api/v1/health`, `GET /actuator/health` — Public health status.
- `POST /api/v1/auth/register` — Register a non-admin account and issue tokens.
- `POST /api/v1/auth/login` — Authenticate and issue tokens.
- `POST /api/v1/auth/refresh` — Rotate a valid refresh token.
- `POST /api/v1/auth/logout` — Revoke a refresh token.

### Users, Profiles, and Notifications

- `GET /api/v1/users/me` — Return the authenticated user account.
- `GET /api/v1/users/me/profile`, `PUT /api/v1/users/me/profile` — View or update the caller's profile.
- `GET /api/v1/notifications`, `GET /api/v1/notifications/unread-count`, `PATCH /api/v1/notifications/{notificationId}/read` — Owner-scoped in-app notifications.

### Food Listings, Recipients, and Requests

- `POST /api/v1/food-listings`, `GET /api/v1/food-listings/mine`, `GET /api/v1/food-listings/{listingId}`, `PUT /api/v1/food-listings/{listingId}` — Provider listing management.
- `POST /api/v1/food-listings/{listingId}/publish`, `POST /api/v1/food-listings/{listingId}/withdraw` — Listing lifecycle transitions.
- `GET /api/v1/food-listings/{listingId}/matches` — Deterministic match candidates for the owning provider.
- `GET /api/v1/recipients/me/requirements`, `PUT /api/v1/recipients/me/requirements` — Recipient needs and capacity.
- `GET /api/v1/food-listings/discover` — Distance-ordered discovery for verified recipients (approximate coordinates).
- `POST /api/v1/food-listings/{listingId}/requests`, `GET /api/v1/recipients/me/requests`, `GET /api/v1/providers/me/requests` — Request creation and history.
- `POST /api/v1/food-requests/{requestId}/accept`, `/reject`, `/cancel` — Request decisions and cancellation.

### Delivery, OTP, and Utilization

- `GET /api/v1/delivery-partners/me/availability`, `PUT /api/v1/delivery-partners/me/availability` — Partner availability.
- `GET /api/v1/delivery-partners/me/assignments/available`, `GET /api/v1/delivery-partners/me/assignments` — Open queue and partner assignments.
- `POST /api/v1/delivery-assignments/{assignmentId}/accept`, `/reject`, `/fail` — Claim, release, or fail an assignment.
- `POST /api/v1/delivery-assignments/{assignmentId}/pickup-otp`, `/delivery-otp` — Issue purpose-bound handoff OTPs (provider / recipient).
- `POST /api/v1/delivery-assignments/{assignmentId}/pickup`, `/delivery` — OTP-gated pickup and delivery confirmation.
- `POST /api/v1/delivery-assignments/{assignmentId}/utilization` — Recipient utilization reporting.

### Administration (`ROLE_ADMIN`)

- `GET /api/v1/admin/dashboard` — Platform counts and unit-grouped quantity outcomes.
- `GET /api/v1/admin/profiles/pending`, `GET /api/v1/admin/users/{userId}/profile` — Verification queue and profile review.
- `PATCH /api/v1/admin/users/{userId}/verification`, `PATCH /api/v1/admin/users/{userId}/status` — Verification decisions and account status updates.
- `GET /api/v1/admin/food-listings`, `GET /api/v1/admin/allocations`, `GET /api/v1/admin/delivery-assignments` — Searchable, paginated monitoring.
- `POST /api/v1/admin/delivery-assignments/{assignmentId}/reassign` — Pre-pickup reassignment.
- `GET /api/v1/admin/audit-events` — Filtered, paginated append-only audit log.

## Security Features

- Stateless Spring Security configuration using OAuth2 resource-server JWT validation with separate access and refresh token decoders enforcing `token_type`, issuer, signature, and expiry.
- Database-backed account status and role verification on every protected access-token request, so deactivated accounts or role changes immediately invalidate existing access tokens.
- BCrypt password hashing, SHA-256 refresh token hashing with rotation on use, and revocation on logout or account deactivation.
- In-memory login throttling (5 failed attempts per remote address per 15-minute window).
- Fail-closed startup guard preventing reuse of `JWT_SECRET_BASE64` as `OTP_HMAC_SECRET_BASE64` outside the `development` profile.
- Purpose-bound, HMAC-SHA256-digested OTP challenges with 10-minute expiration, 5-attempt lockout, hourly issuance throttling, single-use enforcement, and `Cache-Control: no-store` headers.
- Role- and resource-level ownership checks, explicit command endpoints for state transitions, parameterized queries, strict DTO validation, and default-deny routing (`anyRequest().denyAll()`).
- Privacy-aware location disclosure: unassigned delivery partners cannot view exact addresses; recipient discovery rounds pickup coordinates to two decimal places; admin monitoring omits private addresses and listing ingredients.
- Profile verification gates and append-only audit logging protected by PostgreSQL triggers.

## Deployment

- **Frontend (Vercel):** Built from `frontend/` using `npm run build` and configured with `VITE_API_BASE_URL` pointing to the deployed backend.
- **Backend (Render):** Containerized with [backend/Dockerfile](backend/Dockerfile) using a multi-stage Eclipse Temurin Java 21 build/runtime image (`java -Xms64m -Xmx256m -jar app.jar`), exposing port `8080`.
- **Database (Neon):** Managed PostgreSQL database. Flyway automatically validates and applies schema migrations into the `feedconnect` schema on startup; Hibernate runs with `ddl-auto: validate`.
- **CI (GitHub Actions):** [.github/workflows/ci.yml](.github/workflows/ci.yml) runs backend integration tests against PostgreSQL 17 and executes frontend install, production build, and lint checks on pushes and pull requests.

## Important Operational Limitations

- **Food safety policy is demo/development-only:** `FOOD_SAFETY_POLICY_MODE=development-provisional` only checks whether disclosures are ticked and is hard-blocked outside the `development` Spring profile. In production (`disabled`), listing publishing returns HTTP 409 (`safety_policy_unavailable`) until a professionally reviewed policy is integrated.
- **No external OTP delivery channel:** OTP plaintext codes are returned directly in the API response to the authorized issuer (provider or recipient). SMS, email, or push delivery is not implemented.
- **In-app notifications only:** Notifications are stored in PostgreSQL and refreshed by 30-second frontend polling; no push or email delivery exists.
- **No production admin provisioning flow:** Admin accounts cannot self-register. `DevelopmentAdminBootstrap` is strictly limited to the `development` profile and must remain disabled in production.
- **In-memory session tokens:** The frontend holds JWTs in React memory only (not `localStorage` or cookies), so refreshing the browser signs the user out.
- **Single-instance login rate limiter:** `LoginRateLimiter` stores state in memory per JVM instance; multi-instance deployments require a shared limiter and trusted-proxy IP configuration.
- **Exact matching only:** Labels and units must match exactly after normalization. Unit conversion, maximum distance radius cutoffs, and automatic reservation timeouts are not implemented.
- **Public map tiles:** The frontend sends visible map bounds to public OpenStreetMap tile servers. Geocoding, routing, and PostGIS are not used.
- **No retention policy or load benchmarks:** Audit event retention rules are not defined, and the per-request PostgreSQL account-status/role check has not been load-tested at production scale.

## Author

**Sarthak Geete**

- GitHub: https://github.com/Sarthak07M
- Repository: https://github.com/Sarthak07M/FeedConnect
