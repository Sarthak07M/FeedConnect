# FeedConnect

## Project overview

FeedConnect is a planned platform for redirecting suitable surplus food from providers to animal shelters, NGOs, and individual feeders. It is intended to coordinate listing, allocation, pickup, delivery, and utilization while reducing avoidable food waste.

## Problem and solution

Food providers often discard surplus food while animal welfare groups have difficulty obtaining consistent supplies. FeedConnect will provide a shared workflow for publishing food, checking eligibility, matching it to recipients, and coordinating verified delivery. Food safety decisions must be based on rules reviewed by qualified animal welfare or veterinary professionals; not all leftover food is suitable for animals.

## Current and planned capabilities

- Implemented: account registration, authentication, role-based access, user profiles and verification.
- Implemented for local development: provider food listings, development-only disclosure checks, recipient requirements, nearby discovery, deterministic matching, requests, reservations, and cancellation.
- Implemented for local development: delivery-partner availability, assignment acceptance/rejection/reassignment, OTP-verified pickup/delivery, utilization reporting, and assignment history.
- Implemented for local development: persistent in-app workflow notifications, unread counts, mark-as-read, OpenStreetMap-based discovery/assignment maps, and profile location selection.
- Planned: incidents, impact reporting, push/email notification delivery, and route optimization.

## User roles

- **Food provider:** manages a profile and surplus listings.
- **NGO or shelter:** completes verification, describes animal and food needs, and receives or reports donations.
- **Individual feeder:** manages feeding needs and receives suitable donations.
- **Delivery partner or volunteer:** accepts and completes delivery assignments.
- **Administrator:** handles verification, platform oversight, safety incidents, and analytics.

## Technology stack

- **Frontend:** React, Vite, Tailwind CSS, React Router; Leaflet and OpenStreetMap for maps.
- **Backend:** Java 21, Spring Boot, Spring Security, Spring Data JPA/Hibernate, JWT, Maven, REST, OpenAPI.
- **Data and operations:** PostgreSQL, Flyway; PostGIS if justified by location-query needs; Docker Compose and GitHub Actions.
- **Testing:** JUnit and Mockito, with integration and API testing as the system develops.

The foundation uses Spring Boot 4.2.0, Maven Wrapper 3.10.2, React 19.3.1, Vite 8.4.3, Tailwind CSS 4.3.5, Leaflet 1.9.4, React Leaflet 5.0.0, and PostgreSQL 17.12 in the local Docker environment. Phases 2–10 are implemented for local development; Phase 11 admin dashboard and analytics work is in progress.

## Architecture overview

The backend is a modular monolith with controller, service, repository, entity, and DTO boundaries. PostgreSQL is the source of truth. Transactional allocation and row locks protect listing quantity and recipient capacity from concurrent acceptance. Matching uses deterministic exact-label/unit eligibility and distance ordering only; AI/ML functionality is out of scope. See [architecture](docs/ARCHITECTURE.md) for implemented rules and safety limitations.

## Project structure

```text
.
├── backend/                 # Spring Boot application and Maven Wrapper
├── frontend/                # React/Vite application
├── compose.yaml             # Local PostgreSQL service
├── .env.example             # Local configuration template; no real secrets
├── docs/
│   ├── ARCHITECTURE.md
│   ├── PHASES.md
│   └── PRD.md
└── .github/
    ├── copilot-instructions.md
    └── workflows/
        └── ci.yml            # Backend tests and frontend build/lint
```

The backend contains the foundation, authentication/RBAC, profiles, food listings, recipient management, matching/allocation, delivery/OTP/audit, and persistent notifications. Frontend feature areas include role workspaces, profile/location editing, food discovery maps, assigned delivery maps, and a notification center.

## Local development

1. Copy `.env.example` to `.env`; set a local-only database password and replace `JWT_SECRET_BASE64` with a unique, cryptographically random Base64 secret that decodes to at least 32 bytes.
2. Start PostgreSQL with `docker compose up -d` from the repository root. PostgreSQL listens on host port `5433` and container port `5432`; the default `DATABASE_URL` in `.env.example` uses host port `5433`.
3. Start the backend from `backend/` with `.\mvnw.cmd spring-boot:run`.
4. Start the frontend from `frontend/` with `npm ci` and `npm run dev`.

The backend runs on port `8080`, the frontend on port `5173`, and PostgreSQL on host port `5433` (container port `5432`). Health endpoints are `/api/v1/health` and `/actuator/health`. Keep `.env` untracked; the Vite frontend only exposes variables prefixed with `VITE_`.

### Optional local administrator bootstrap

The bootstrap is disabled by default. To create a local administrator, explicitly set `FEEDCONNECT_DEV_ADMIN_BOOTSTRAP_ENABLED=true`, `FEEDCONNECT_DEV_ADMIN_BOOTSTRAP_EMAIL`, and a unique `FEEDCONNECT_DEV_ADMIN_BOOTSTRAP_PASSWORD` of at least 20 characters (maximum 72 UTF-8 bytes) in the ignored `.env`, then start with the `development` Spring profile. Startup fails if enabled under another profile or if the email belongs to a non-admin/inactive account. An existing active administrator and its password are never changed. Disable the flag after the account is created; credentials are never logged, no default password is provided, and this feature must not be enabled in production.

## Authentication API (Phase 2)

- `POST /api/v1/auth/register` — create a non-admin account and return access/refresh tokens.
- `POST /api/v1/auth/login` — authenticate and return tokens.
- `POST /api/v1/auth/refresh` — rotate a valid refresh token.
- `POST /api/v1/auth/logout` — revoke a refresh token.
- `GET /api/v1/users/me` — return the authenticated account.

Access tokens expire after 15 minutes; refresh tokens after 30 days. Refresh tokens are stored as SHA-256 hashes and rotated on use. The React app keeps tokens in memory only, so a page reload requires signing in again. Admin accounts cannot self-register and require secure out-of-band provisioning.

## User and profile API (Phase 3)

- `GET /api/v1/users/me/profile` — view the authenticated user's profile and computed completion/verification status.
- `PUT /api/v1/users/me/profile` — create or replace the caller's shared contact/location details and role-specific profile.
- `GET /api/v1/admin/profiles/pending?page=0&size=20` — paginated admin verification queue (page size capped at 50).
- `GET /api/v1/admin/users/{userId}/profile` — admin review of a user's profile.
- `PATCH /api/v1/admin/users/{userId}/verification` — verify or reject a pending profile; a rejection requires a reason.
- `PATCH /api/v1/admin/users/{userId}/status` — activate or disable an account with an administrative reason.

Provider types are HOSTEL, PG, MESS, RESTAURANT, and CANTEEN. Recipient profiles include organization name where applicable, animal categories, food requirements, capacity/unit, and availability. Delivery profiles distinguish VOLUNTEER and PROFESSIONAL. Partial profiles are saved as incomplete drafts; coordinates are optional but must be supplied as a valid latitude/longitude pair. Profile completion is computed, not stored. Profile edits after verification or rejection return verification to PENDING. Verification and account-status transitions are recorded in PostgreSQL.

## Listings, recipients, and allocation APIs (Phases 4–6)

- `POST /api/v1/food-listings`, `GET /api/v1/food-listings/mine`, `GET /api/v1/food-listings/{listingId}`, and `PUT /api/v1/food-listings/{listingId}` — provider-owned listing drafts.
- `POST /api/v1/food-listings/{listingId}/publish` and `/withdraw` — listing lifecycle commands.
- `GET /api/v1/recipients/me/requirements` and `PUT /api/v1/recipients/me/requirements` — recipient requirements and availability.
- `GET /api/v1/food-listings/discover` — paginated, distance-ordered listings for verified recipients.
- `GET /api/v1/food-listings/{listingId}/matches` — paginated deterministic candidates for the owning provider.
- `POST /api/v1/food-listings/{listingId}/requests`, `GET /api/v1/recipients/me/requests`, and `GET /api/v1/providers/me/requests` — request creation and history.
- `POST /api/v1/food-requests/{requestId}/accept`, `/reject`, and `/cancel` — authorized request decisions and cancellation.

Requests do not reserve stock until the provider accepts. Acceptance locks the listing and recipient requirement, then atomically creates a reservation and reduces remaining listing quantity. Cancellation of an accepted request before its pickup deadline releases that reservation; expiration does not restore expired stock. Units must match exactly, and there is no reservation timeout or distance cutoff yet.

Food eligibility remains a disclosure-only provisional development policy, not a safety assessment. It is disabled by default and cannot be enabled outside the `development` profile. Qualified animal-welfare or veterinary review is required before real-world use.

## Delivery API (Phase 7)

- `GET /api/v1/delivery-partners/me/availability` and `PUT /api/v1/delivery-partners/me/availability` — view and update verified partner availability.
- `GET /api/v1/delivery-partners/me/assignments/available` and `/assignments` — list open work and the partner's current/history assignments.
- `POST /api/v1/delivery-assignments/{assignmentId}/accept|reject|pickup|delivery|fail` — accept, release, progress, or fail an owned delivery.
- `GET /api/v1/admin/delivery-assignments` and `POST /api/v1/admin/delivery-assignments/{assignmentId}/reassign` — admin oversight and pre-pickup reassignment.

An assignment is created atomically when a provider accepts a food request; existing reserved allocations are backfilled to the open queue. A partner can hold one active assignment at a time. Pickup and destination addresses are hidden from unassigned partners and returned only to the assigned partner (or the relevant provider/recipient).

## OTP verification and utilization API (Phase 8)

- `POST /api/v1/delivery-assignments/{assignmentId}/pickup-otp` — verified provider issues a pickup code.
- `POST /api/v1/delivery-assignments/{assignmentId}/delivery-otp` — verified recipient issues a delivery code.
- `POST /api/v1/delivery-assignments/{assignmentId}/pickup` — assigned partner confirms pickup with the code.
- `POST /api/v1/delivery-assignments/{assignmentId}/delivery` — assigned partner confirms delivery with the code, delivered quantity in the reserved listing unit, and optional proof notes.
- `POST /api/v1/delivery-assignments/{assignmentId}/utilization` — recipient records utilized, partially utilized, or unsuitable quantities.

Challenges are purpose-bound, HMAC-digested, valid for 10 minutes, limited to five failed attempts and five issues per assignment/purpose per hour, and single-use. OTP responses use `Cache-Control: no-store`; plaintext codes are shown only to the authorized issuer for local development. Delivery and verification actions are recorded in append-only audit events. A production OTP delivery channel and audit retention policy are not implemented.

## Maps and notifications (Phase 9)

- `GET /api/v1/notifications?page=0&size=10&unreadOnly=false` — authenticated user's notifications; page size is capped at 50.
- `GET /api/v1/notifications/unread-count` — authenticated user's unread count.
- `PATCH /api/v1/notifications/{notificationId}/read` — mark an owned notification as read; notifications belonging to another user are not disclosed.

Workflow notifications are persisted in PostgreSQL and created in the corresponding domain transaction for request, assignment, delivery, utilization, verification, and account-status events. The frontend refreshes the notification center periodically; push/email delivery is not implemented. Recipient discovery maps display pickup coordinates rounded to two decimal places; exact delivery coordinates are returned only to authorized assignment parties. Profile forms support coordinate entry, map selection, and browser geolocation. OpenStreetMap tiles are attributed; the visible map area is sent to its public tile service. Geocoding, route calculation, PostGIS, and paid map providers are not used.

## Admin dashboard and analytics (Phase 11)

- `GET /api/v1/admin/dashboard` — platform counts and donated, delivered, utilized, and expired quantities grouped by exact unit.
- `GET /api/v1/admin/food-listings?page=0&size=20&status=&search=` — paginated listing monitoring.
- `GET /api/v1/admin/allocations?page=0&size=20&status=&search=` — paginated allocation monitoring.
- `GET /api/v1/admin/delivery-assignments?page=0&size=20&status=&search=` — paginated delivery monitoring.
- `GET /api/v1/admin/audit-events?page=0&size=20&aggregateType=&action=&from=&to=` — filtered, paginated append-only audit events.

All endpoints require an active ADMIN account; page size is capped at 50. Monitoring responses omit private pickup/delivery addresses and listing ingredients. Search and status filters are validated server-side. Quantity outcomes are aggregated by their stored unit without conversion.

## Development status

Phases 0–12 are complete for local development review; Phase 13 has not started. Phase 10 includes the opt-in, development-profile-only administrator bootstrap and verified authenticated browser workflows using isolated local provider, NGO recipient, and delivery-partner test accounts. The workflows covered profile verification, listing creation/publication, deterministic matching, request/allocation, assignment acceptance, pickup OTP, delivery OTP, and delivery confirmation. Test listing data was explicitly marked as test-only and did not represent real food. Phase 11 adds the protected admin dashboard, unit-compatible quantity metrics, searchable/paginated monitoring, and audit-event filters. `AdminDashboardIntegrationTest` passes (**2 tests**); the dashboard, listing, and audit APIs returned live data for the local administrator. Phase 12 closes access-token use after account deactivation/role change and rejects JWT/OTP key reuse outside development.

PostgreSQL is configured on host port `5433`; Flyway V13 is applied. The final backend suite passes (**44 tests across 11 suites**, 0 failures/errors/skips); frontend production build and lint pass. The local browser loaded the login page at desktop/mobile viewport sizes and confirmed cross-origin health (`200`, `{"status":"UP"}`); authenticated provider, recipient, and delivery-partner critical paths passed. Admin dashboard summary, listing, and audit APIs returned live data for the local administrator. No hosted GitHub Actions run or load/performance benchmark is claimed. The account-status lookup added to each access-token validation request has not been load-tested; agreed performance thresholds and representative production-scale data are unavailable. See [phase progress](docs/PHASES.md) for production blockers and next steps.

## Documentation

- [Product requirements](docs/PRD.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Development phases and progress checklist](docs/PHASES.md)
- [Repository coding instructions](.github/copilot-instructions.md)

## Assumptions and open decisions

The initial release focuses on animal welfare and surplus food redistribution in a single launch region. Launch geography, organization verification evidence, professionally reviewed food eligibility policy, distance and quantity units, production OTP delivery channel and audit retention, map-tile privacy/usage policy, and operational ownership of safety decisions remain to be agreed before real-world use. Admin provisioning must be operationally defined before production admin workflows; the in-memory login limiter must be replaced with a shared limiter before multi-instance operation. Production must configure a distinct OTP HMAC secret; startup now rejects key reuse outside development.
