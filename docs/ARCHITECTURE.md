# Architecture

This document summarizes the system design, data model, concurrency guarantees, and security boundaries implemented in FeedConnect.

## System Architecture

FeedConnect is a modular monolith. A React single-page application calls a stateless Spring Boot REST API over HTTPS. The API owns all business rules, authorization, and persistence; PostgreSQL is the system of record, and Flyway manages schema migrations inside the `feedconnect` schema. External OpenStreetMap tiles are used solely for map rendering and never hold workflow state.

```mermaid
flowchart LR
    U[Provider, recipient, partner, administrator] --> FE[React application]
    FE -->|HTTPS REST / JWT| API[Spring Boot modular monolith]
    API --> AUTH[auth]
    API --> USERS[users]
    API --> FOOD[food]
    API --> RECIP[recipients]
    API --> DELIVERY[delivery]
    API --> NOTIFY[notifications]
    API --> ADMIN[admin]
    AUTH --> DB[(PostgreSQL)]
    USERS --> DB
    FOOD --> DB
    RECIP --> DB
    DELIVERY --> DB
    NOTIFY --> DB
    ADMIN --> DB
    FE -->|Attributed tile requests| MAP[OpenStreetMap]
```

## Module Structure

Each backend package separates controllers, services, repositories, entities, domain enums, and DTOs. Entities are never returned directly from REST endpoints.

- `auth`: registration, login, refresh token rotation/revocation, HS256 JWT issuance, and in-memory login throttling.
- `users`: account lifecycle, shared and role-specific profiles, computed completion, admin verification queue, and status/verification event history.
- `food`: listing drafts/lifecycle, development-only disclosure eligibility gate, scheduled expiration, discovery, deterministic matching, requests, and atomic allocations.
- `recipients`: requirement/capacity management and haversine distance calculation.
- `delivery`: partner availability, assignment lifecycle, OTP-gated pickup/delivery verification, utilization reporting, and append-only audit events.
- `notifications`: owner-scoped persistent in-app notifications created transactionally with domain events.
- `admin`: dashboard summary counts, unit-grouped quantity metrics, searchable/paginated monitoring DTOs, and audit event filters.
- `config`: Spring Security filter chain, JWT decoders/validators, CORS policy, clock bean, and dev-only admin bootstrap.
- `exception`: unified error responses and security handlers.
- `health`: `/api/v1/health` readiness endpoint.

## Data Model

```mermaid
erDiagram
    USER ||--o| PROVIDER_PROFILE : has
    USER ||--o| RECIPIENT_PROFILE : has
    USER ||--o| DELIVERY_PARTNER_PROFILE : has
    USER ||--o| USER_PROFILE : has
    USER ||--o{ PROFILE_VERIFICATION_EVENT : subject
    USER ||--o{ ACCOUNT_STATUS_EVENT : subject
    USER ||--o{ FOOD_LISTING : creates
    USER ||--o{ RECIPIENT_REQUIREMENT : declares
    FOOD_LISTING ||--o{ FOOD_LISTING_SUITABILITY : tagged_by
    FOOD_LISTING ||--o{ FOOD_REQUEST : requested_for
    USER ||--o{ FOOD_REQUEST : requests
    RECIPIENT_REQUIREMENT ||--o{ FOOD_REQUEST : uses
    FOOD_REQUEST ||--o| FOOD_ALLOCATION : accepted_as
    FOOD_LISTING ||--o{ FOOD_ALLOCATION : reserves
    USER ||--o{ FOOD_ALLOCATION : recipient
    RECIPIENT_REQUIREMENT ||--o{ FOOD_ALLOCATION : consumes_capacity
    FOOD_REQUEST ||--o{ FOOD_REQUEST_EVENT : changes
    FOOD_ALLOCATION ||--o{ FOOD_ALLOCATION_EVENT : changes
    FOOD_ALLOCATION ||--o| DELIVERY_ASSIGNMENT : fulfilled_by
    USER ||--o{ DELIVERY_ASSIGNMENT : partner
    DELIVERY_ASSIGNMENT ||--o{ OTP_CHALLENGE : verified_by
    DELIVERY_ASSIGNMENT ||--o| DELIVERY_UTILIZATION : reports
    USER ||--o{ IN_APP_NOTIFICATION : receives
```

Key schema invariants enforced in PostgreSQL (schema `feedconnect`):

- **Profiles and roles:** `user_profiles` holds shared contact, coordinate, and verification data. Role-specific rows live in `provider_profiles`, `recipient_profiles`, and `delivery_partner_profiles` with composite foreign keys binding each detail row to the matching account role. Latitude/longitude must be supplied as a valid pair.
- **Listings and suitability:** `food_listings.quantity_total` records the published amount; `quantity_remaining` tracks unreserved stock. Normalized discovery labels live in `food_listing_suitability`.
- **Requests and allocations:** Requests have a composite foreign key binding `requirement_id` to its recipient. A partial unique index prevents duplicate active (`REQUESTED` or `ACCEPTED`) requests for the same listing/recipient pair. Each accepted request produces at most one `food_allocations` row.
- **Deliveries:** `delivery_assignments.partner_id` is nullable until acceptance; each allocation maps to at most one assignment. A delivery partner can hold only one active assignment at a time.
- **OTP challenges:** `otp_challenges` stores an HMAC-SHA256 digest (`code_digest`) rather than plaintext codes. A partial unique index enforces at most one `ACTIVE` challenge per assignment and purpose (`PICKUP` or `DELIVERY`).
- **Utilization:** `delivery_utilizations` is unique per assignment and enforces consistency between `status` (`UTILIZED`, `PARTIALLY_UTILIZED`, `UNSUITABLE`), `quantity_received`, `quantity_utilized`, and required notes for unsuitable outcomes.
- **Append-only audit log:** `audit_events` stores polymorphic `(aggregate_type, aggregate_id)` history populated both directly (OTP and utilization actions) and by PostgreSQL `AFTER INSERT` triggers on domain event tables. A `BEFORE UPDATE OR DELETE` trigger rejects mutations.
- **Notifications:** `notifications` stores owner-scoped workflow alerts with recipient/time and partial unread indexes.

## Matching and Allocation Rules

- Expired, withdrawn, and ineligible listings are excluded before matching or discovery.
- Recipients must be active, verified, available, and have exact normalized matches on `animal_category`, `food_requirement`, and unit, plus sufficient remaining capacity.
- Ordering is deterministic using the haversine distance formula (Earth radius constant `6371.0088 km`), followed by pickup deadline and ID tie-breakers. No distance cutoff, unit conversion, or AI/ML scoring is used.
- Creating a food request does not reserve stock. Acceptance rechecks listing state, deadline, remaining stock, and recipient eligibility/capacity inside one transaction, creates the allocation, decrements stock, and opens a delivery assignment.
- Cancelling a reserved allocation before its pickup deadline releases stock and capacity. Scheduled expiration marks overdue listings, requests, and allocations expired without restoring expired stock.

## Transactions and Lock Ordering

State-changing workflows execute in service-layer transactions with consistent pessimistic lock ordering to prevent deadlocks and race conditions:

- **Allocation and cancellation:** `food_listings` → `recipient_requirements` → `food_requests`.
- **Delivery transitions:** `food_listings` → `food_allocations` → `delivery_assignments` → `delivery_partner_availability`.
- **OTP verification:** locks the active `otp_challenges` row so concurrent or replayed submissions cannot consume the same code twice.

## Authentication and Security Boundaries

- **JWT lifecycle:** Access tokens (`token_type=access`, default 15 minutes) and refresh tokens (`token_type=refresh`, default 30 days) use HS256 with separate Spring Security `JwtDecoder` beans enforcing token type, issuer, signature, and expiry.
- **Immediate revocation on deactivation/role change:** The access-token validator checks `existsByIdAndStatusAndRole` in PostgreSQL on each protected request. Disabling an account also revokes its stored refresh tokens.
- **Secret separation:** Outside the `development` profile, startup fails if `OTP_HMAC_SECRET_BASE64` matches `JWT_SECRET_BASE64` or decodes to fewer than 32 bytes.
- **Privacy minimization:** Unassigned delivery partners do not receive exact addresses. Recipient discovery rounds pickup coordinates to two decimal places while preserving precise server-side distance ordering. Admin monitoring endpoints omit private addresses and listing ingredients.
- **Safety gate:** `FoodSafetyEligibilityService` rejects `development-provisional` outside the `development` profile; when `disabled`, publishing returns HTTP 409 (`safety_policy_unavailable`).
- **Bootstrap guard:** `DevelopmentAdminBootstrap` is disabled by default, fails startup outside the `development` profile, requires a 20+ character password (max 72 UTF-8 bytes), never alters existing accounts, and never logs credentials.
- **Frontend token storage:** React stores tokens in memory only; no JWT is persisted to `localStorage` or cookies.

## Testing Strategy

Backend verification combines unit tests and PostgreSQL-backed integration tests covering authentication, RBAC, immediate revocation for disabled accounts, profile verification, food listing lifecycles, concurrent stock/capacity contention, delivery assignment races, OTP expiry/lockout/single-use enforcement, notifications, append-only audit triggers, and admin dashboard queries. Frontend checks run Oxlint and the Vite production build. CI enforces both suites on every push and pull request.
