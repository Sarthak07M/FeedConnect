# Architecture

**Status:** Phases 0–12 are complete for local development review, including authenticated provider, recipient, and delivery-partner browser workflows and a protected admin dashboard. The final backend suite passes (44 tests across 11 suites), frontend build/lint pass, Flyway is at V13, and admin dashboard/listing/audit APIs were verified against local PostgreSQL. No load benchmark or production approval is claimed. Food eligibility is provisional and not approved for real-world use.

## System architecture

Use a modular monolith for the initial product. A React single-page application calls a Spring Boot REST API. The API owns business rules and persistence; PostgreSQL is the system of record. Flyway manages schema changes. External map tiles/geocoding and notification delivery are integration boundaries, not trusted sources of workflow state.

```mermaid
flowchart LR
    U[Provider, recipient, partner, administrator] --> FE[React application]
    FE -->|HTTPS REST / JWT| API[Spring Boot modular monolith]
    API --> AUTH[Identity and access]
    API --> FOOD[Food and eligibility]
    API --> MATCH[Matching and allocation]
    API --> DELIVERY[Delivery and verification]
    API --> PROFILE[Profiles and verification]
    API --> ADMIN[Administration, audit, analytics]
    AUTH --> DB[(PostgreSQL)]
    FOOD --> DB
    MATCH --> DB
    DELIVERY --> DB
    PROFILE --> DB
    ADMIN --> DB
    API --> NOTIFY[Persistent in-app notifications]
    NOTIFY --> DB
    FE -->|Attributed tile requests| MAP[OpenStreetMap]
```

## Backend and frontend structure

Backend modules should own their domain behavior and expose application services to controllers. Controllers handle HTTP mapping and validation; services enforce use cases and transaction boundaries; repositories encapsulate persistence; entities remain persistence models; DTOs define API contracts. Avoid exposing entities directly.

Planned backend package areas: `auth`, `users`, `providers`, `recipients`, `food`, `matching`, `allocation`, `delivery`, `notifications`, `admin`, and shared configuration/error handling. Keep module boundaries practical; split modules only when ownership or complexity warrants it.

Frontend areas: shared API/authentication, role-based routes, and role-specific provider, recipient, delivery, and administration screens. Frontend permissions improve user experience but never replace backend authorization.

## Module responsibilities

- **Identity/access:** authentication, token lifecycle, roles, and authorization policy.
- **Profiles/verification:** account details, recipient needs and capacity, provider and organization verification.
- **Food/eligibility:** listing lifecycle, quantity and deadline validation, safety eligibility policy enforcement.
- **Matching/allocation:** candidate filtering/ranking and atomic quantity reservation.
- **Delivery:** assignment lifecycle, partner acceptance, pickup/delivery state, and handoff verification.
- **Notifications:** persist owner-scoped in-app event notifications in the triggering domain transaction; external push/email delivery is not implemented.
- **Administration/audit/analytics:** moderation, incident handling, immutable state-change history, and derived reporting.

## Data model and relationships

The following is a logical starting point, not a finalized schema. Use primary keys, foreign keys, check constraints, timestamps, and indexes appropriate to access patterns. Keep quantities and units explicit; decide whether coordinates use PostGIS after measuring query requirements.

```mermaid
erDiagram
    USER ||--o| PROVIDER_PROFILE : has
    USER ||--o| RECIPIENT_PROFILE : has
    USER ||--o| DELIVERY_PARTNER_PROFILE : has
    USER ||--o| USER_PROFILE : has
    USER ||--o{ PROFILE_VERIFICATION_EVENT : subject
    USER ||--o{ PROFILE_VERIFICATION_EVENT : actor
    USER ||--o{ ACCOUNT_STATUS_EVENT : subject
    USER ||--o{ ACCOUNT_STATUS_EVENT : actor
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
    FOOD_LISTING ||--o{ AUDIT_EVENT : changes
    FOOD_REQUEST ||--o{ AUDIT_EVENT : changes
    FOOD_ALLOCATION ||--o{ AUDIT_EVENT : changes
    DELIVERY_ASSIGNMENT ||--o{ AUDIT_EVENT : changes
    USER ||--o{ AUDIT_EVENT : actor
    USER ||--o{ IN_APP_NOTIFICATION : receives

    USER {
        uuid id PK
        string email UK
        string role
        string status
        datetime created_at
    }
    USER_PROFILE {
        uuid user_id PK,FK
        string contact_name
        string phone_number
        string address_line1
        string address_line2
        string city
        string region
        string postal_code
        string country_code
        decimal latitude
        decimal longitude
        string verification_status
        string verification_notes
        uuid verified_by FK
        datetime verified_at
    }
    PROVIDER_PROFILE {
        uuid user_id PK,FK
        string organization_name
        string provider_type
    }
    RECIPIENT_PROFILE {
        uuid user_id PK,FK
        string organization_name
        string animal_categories
        string food_requirements
        decimal capacity
        string capacity_unit
        string availability
    }
    DELIVERY_PARTNER_PROFILE {
        uuid user_id PK,FK
        string partner_type
        string transport_mode
        string availability
    }
    PROFILE_VERIFICATION_EVENT {
        uuid id PK
        uuid user_id FK
        uuid actor_user_id FK
        string previous_status
        string new_status
        string reason
        datetime occurred_at
    }
    ACCOUNT_STATUS_EVENT {
        uuid id PK
        uuid user_id FK
        uuid actor_user_id FK
        string previous_status
        string new_status
        string reason
        datetime occurred_at
    }
    FOOD_LISTING {
        uuid id PK
        uuid provider_id FK
        decimal quantity_total
        string quantity_unit
        datetime pickup_deadline
        string status
        string eligibility_status
    }
    FOOD_LISTING_SUITABILITY {
        uuid id PK
        uuid listing_id FK
        string animal_category
        string food_requirement
    }
    RECIPIENT_REQUIREMENT {
        uuid id PK
        uuid recipient_id FK
        string animal_category
        string food_requirement
        decimal capacity
        string capacity_unit
        string availability
    }
    FOOD_REQUEST {
        uuid id PK
        uuid listing_id FK
        uuid recipient_id FK
        uuid requirement_id FK
        decimal requested_quantity
        string quantity_unit
        string status
    }
    FOOD_ALLOCATION {
        uuid id PK
        uuid request_id FK,UK
        uuid listing_id FK
        uuid recipient_id FK
        uuid requirement_id FK
        decimal quantity_reserved
        string status
    }
    FOOD_REQUEST_EVENT {
        uuid id PK
        uuid request_id FK
        uuid actor_user_id FK "nullable for system expiration"
        string previous_status
        string new_status
        datetime occurred_at
    }
    FOOD_ALLOCATION_EVENT {
        uuid id PK
        uuid allocation_id FK
        uuid actor_user_id FK "nullable for system expiration"
        string previous_status
        string new_status
        datetime occurred_at
    }
    DELIVERY_ASSIGNMENT {
        uuid id PK
        uuid allocation_id FK
        uuid partner_id FK "nullable until accepted"
        string status
    }
    AUDIT_EVENT {
        uuid id PK
        uuid actor_id FK
        string entity_type
        uuid entity_id
        string action
        datetime occurred_at
    }
    IN_APP_NOTIFICATION {
        uuid id PK
        uuid recipient_user_id FK
        string notification_type
        string title
        string message
        string resource_type
        uuid resource_id
        datetime created_at
        datetime read_at
    }
```

`DELIVERY_ASSIGNMENT.partner_id` is nullable until a partner accepts; enforce at most one assignment per allocation and update the assignment on reassignment while retaining an audit event. Capacity is scoped to each recipient requirement and explicit unit, rather than one unqualified profile-wide number. Food listing ingredients, preparation, storage, and pickup details are stored on `food_listings`; exact suitability labels are separate rows.

Treat `FOOD_LISTING.quantity_total` as the published amount. Available quantity is maintained as `quantity_remaining`; reserved amounts are represented by `FOOD_ALLOCATION` rows in `RESERVED` status. V5–V7 add `food_listings`, suitability tags, `recipient_requirements`, `food_requests`, `food_allocations`, and append-only lifecycle/request/allocation event records. Requests have a composite foreign key tying the requirement to its recipient; a partial unique index prevents more than one `REQUESTED` or `ACCEPTED` request for a listing/recipient pair. Each accepted request has at most one allocation. Request states are `REQUESTED`, `ACCEPTED`, `REJECTED`, `CANCELLED`, or `EXPIRED`; allocation states are `RESERVED`, `CANCELLED`, or `EXPIRED`.

Phase 8 adds `otp_challenges`, `delivery_utilizations`, and append-only `audit_events` in V9. Challenges reference delivery assignments, store an HMAC-SHA256 digest rather than the OTP, and track purpose, state, attempts, issuer, expiry, and consumption time. A partial unique index permits one active challenge per assignment/purpose; V10–V11 normalize column types to match the entity model. Utilization is unique per assignment and constrains received/utilized quantities and status. Audit rows use a polymorphic aggregate type/id without an aggregate foreign key; database triggers copy domain-event inserts and prevent audit-row updates/deletes. OTP issue/verification and utilization actions are also written directly to the audit table. Retention and privacy controls must be defined before production.

Phase 9 adds `notifications` in V12 with an active-user foreign key, constrained notification/resource types, creation/read timestamps, and recipient/time plus partial unread indexes. Notification records are created in the same transaction as the triggering request, assignment, delivery, utilization, verification, or account-status event. Owner-scoped APIs list notifications, count unread items, and mark a notification as read. This is persistent in-app delivery only; there is no push/email provider, preference model, or retry queue.

Delivery quantity and recipient utilization use the listing's exact quantity unit; no conversion is performed. A recipient can report the verified delivered amount as utilized, partially utilized, or unsuitable with a reason.

The implemented Phase 3 schema uses `user_profiles` for shared contact/location and verification state, with one role-specific row in `provider_profiles`, `recipient_profiles`, or `delivery_partner_profiles`. A composite foreign key ties each role profile to the matching account role and prevents role changes while the detail row exists; no API supports role changes. Latitude and longitude are optional as a pair and range-checked; recipient capacity must be positive when supplied. Partial profile drafts are permitted. Completion is computed from the fields required for each role rather than persisted as a potentially stale flag. Flyway V4 creates these tables and check constraints without altering prior migrations. Verification and account activation/deactivation changes are recorded in separate event tables in the same transaction.

## API design overview

Use versioned, resource-oriented JSON endpoints under `/api/v1`. Validate request DTOs at the boundary, return consistent error bodies, use pagination for collections, and document contracts with OpenAPI. Example resource groups:

- `/auth`, `/users`, `/profiles`, `/verification`
- `/food-listings`, `/food-listings/{id}/eligibility`
- `/matches`, `/allocations`
- `/delivery-assignments`, `/delivery-assignments/{id}/accept`
- `/delivery-assignments/{id}/pickup`, `/delivery-assignments/{id}/delivery`
- `/utilization`, `/reports`, `/admin`

Use explicit command endpoints for state transitions rather than accepting arbitrary status updates. Apply resource-level ownership and role checks in addition to endpoint-level authorization.

Implemented domain endpoints include provider listing draft/lifecycle operations (`/food-listings`), recipient requirements (`/recipients/me/requirements`), recipient discovery (`/food-listings/discover`), provider match candidates (`/food-listings/{listingId}/matches`), request history/creation, `/food-requests/{requestId}/accept|reject|cancel`, delivery-partner availability, assignment listing, acceptance/rejection, OTP issuance (`/delivery-assignments/{assignmentId}/pickup-otp|delivery-otp`), OTP-gated pickup/delivery confirmation, utilization reporting, failure, and admin reassignment. Authenticated notification routes are `GET /api/v1/notifications`, `GET /api/v1/notifications/unread-count`, and owner-scoped `PATCH /api/v1/notifications/{notificationId}/read`. Location selection reuses the profile update API; maps add no geocoding or location endpoint.

Phase 11 adds `GET /api/v1/admin/dashboard`, paginated `GET /api/v1/admin/food-listings`, `/api/v1/admin/allocations`, and `/api/v1/admin/delivery-assignments` with status/search filters, plus paginated `GET /api/v1/admin/audit-events` with aggregate/action/time filters. Responses omit private location addresses and food ingredients. Quantity metrics preserve each stored unit. All admin endpoints require the ADMIN role and verify that the account is active.

## Authentication and authorization

Phase 2 uses Spring Security's stateless OAuth2 resource-server JWT filter and an authentication manager backed by the user repository. Store passwords with BCrypt. Normalize email to lowercase and enforce uniqueness in PostgreSQL. Account roles are the PRD roles `FOOD_PROVIDER`, `ANIMAL_NGO`, `INDIVIDUAL_FEEDER`, `DELIVERY_PARTNER`, and `ADMIN`; self-registration permits only the first four, and roles cannot be changed through public APIs.

Access tokens use HS256 and expire after 15 minutes. Refresh tokens are JWTs expiring after 30 days; each successful refresh rotates the token and invalidates the previous one. Persist only SHA-256 hashes of refresh tokens; logout revokes the submitted refresh token. Access tokens are not individually revoked on logout and remain usable until their short expiry. Keep both token values in React memory only (not localStorage or cookies); page reload requires a new sign-in. Send token responses with `Cache-Control: no-store`.

Configure `JWT_SECRET_BASE64` through the ignored local `.env` or protected deployment secrets. It must decode to at least 32 random bytes. The issuer is `feedconnect` by default; token lifetimes and issuer are configurable. Separate decoders enforce the `access` versus `refresh` token type, issuer, signature, and expiry. Access-token validation also checks the current account status and role in PostgreSQL, so deactivation or role changes invalidate existing access tokens on the next request.

The login throttle permits five failed attempts per remote address in a 15-minute window. It is bounded and in-memory for the initial single-process local environment; production multi-instance deployments must use a shared rate limiter and correctly configured trusted-proxy client IP handling. Admin self-registration is prohibited. A one-time local bootstrap is opt-in via environment variables, requires the `development` profile and a 20-character minimum password, creates an active ADMIN only when the email is unused, and never promotes, reactivates, or resets an existing account. It fails startup outside the development profile and never logs credentials. This is not a production provisioning mechanism; production admin provisioning must use an audited operational process. Enforce least privilege and ownership checks for resource APIs. Never log passwords, tokens, or secrets.

Implemented endpoints:

| Method and path | Access | Behavior |
| --- | --- | --- |
| `POST /api/v1/auth/register` | Public | Create an allowed-role account; returns 201 and tokens. |
| `POST /api/v1/auth/login` | Public | Authenticate; returns 200 and tokens. |
| `POST /api/v1/auth/refresh` | Public, refresh JWT in body | Rotate refresh token; returns 200 and new token pair. |
| `POST /api/v1/auth/logout` | Public, refresh JWT in body | Revoke refresh token; returns 204. |
| `GET /api/v1/users/me` | Access JWT | Return current user DTO. |
| `GET /api/v1/users/me/profile` | Access JWT | Return caller's profile, computed completion, verification, and account status. |
| `PUT /api/v1/users/me/profile` | Access JWT | Create or replace the caller's shared and role-specific profile fields. |
| `GET /api/v1/admin/profiles/pending?page=0&size=20` | ADMIN | Return a page of profiles awaiting verification; size is capped at 50. |
| `GET /api/v1/admin/users/{userId}/profile` | ADMIN | Read a user's profile for verification review. |
| `PATCH /api/v1/admin/users/{userId}/verification` | ADMIN | Verify/reject a pending profile; rejection requires a reason. |
| `PATCH /api/v1/admin/users/{userId}/status` | ADMIN | Activate/deactivate an account and record the reason. |

`/api/v1/admin/**` requires `ROLE_ADMIN`; service methods also confirm the administrator account is active in the database. Only PENDING profiles can be reviewed; profile edits after verification or rejection reset the status to PENDING. An administrator cannot deactivate their own account. Disabling an account revokes its refresh tokens and causes existing access tokens to fail validation. Unknown endpoints are denied by default. Errors use 400 for invalid input/roles, 401 for missing or invalid credentials/tokens, 403 for insufficient role, 404 for missing users/profiles, 409 for duplicate email or invalid state transitions, and 429 for login throttling.

## Matching and delivery logic

First exclude expired, withdrawn, or safety-ineligible food. Filter active, verified recipients by exact normalized animal-category and food-requirement labels, availability, compatible exact units, remaining capacity, remaining stock, and pickup deadline. Provider candidates and recipient discovery use deterministic haversine distance ordering with a `6371.0088 km` Earth-radius constant, then deadline/ID tie-breaks; there is no configured maximum radius. A pending or accepted request suppresses duplicate matches for that listing/recipient pair. No unit conversions or inferred suitability are performed. Do not use AI/ML, learned scoring, or predictive matching. Matching is advisory until allocation is committed and does not replace professional safety review.

Creating a recipient request does not reserve stock. Provider acceptance rechecks listing state/deadline/remaining quantity and recipient verification, availability, capacity, labels, and unit. In one transaction it creates the allocation, reduces `quantity_remaining`, updates listing/request states, and writes events. Rejection does not reserve stock. Cancellation of a pending request closes it; cancellation of a reserved allocation before the pickup deadline restores listing quantity and recipient capacity. The expiration job marks due listings, requests, and allocations expired without restoring expired stock. Reservation timeout is not implemented. State commands enforce allowed transitions and acceptance is idempotent for the same provider/request.

## Transactions and concurrency

Place each state-changing use case in a service-layer transaction. Allocation and cancellation lock the listing first and then the recipient requirement and request before changing reservation state. Delivery transitions use the same listing → allocation → assignment → partner-availability lock order; OTP verification locks the active challenge, so replayed or concurrent use cannot consume it twice. Listing row locks serialize concurrent reservations; requirement row locks serialize capacity checks; unique request/allocation and assignment/allocation constraints prevent duplicates. Database checks constrain listing quantity and valid assignment states. PostgreSQL integration tests verify allocation/assignment contention and OTP expiry, lockout, and single-use state.

## Security and safety considerations

- Validate and normalize all external input; use parameterized persistence queries.
- Apply HTTPS in deployed environments, secure CORS/CSRF policy appropriate to token transport, rate limits for authentication and OTP attempts, and safe error responses. Store OTP verifiers rather than plaintext codes; bind each one-time, expiring challenge to its purpose and relevant handoff. OTP responses use `Cache-Control: no-store`; never log codes. Startup rejects reuse of the JWT signing key as the OTP HMAC key outside the development profile. Production must use a distinct, secret-managed OTP HMAC key and an approved delivery channel.
- Protect personal data and precise locations with role-based access, minimization, retention, and audit controls.
- Recipient discovery returns pickup coordinates rounded to two decimal places; distance ranking still uses precise server-side coordinates. Exact pickup/destination coordinates are included only in responses for authorized delivery parties. Map UI uses attributed OpenStreetMap tiles and discloses that the visible map area is sent to its public tile service.
- Restrict admin capabilities; audit verification, moderation, allocation, and delivery actions.
- Do not treat listing or automated rules as a guarantee of animal safety. Qualified professionals must approve eligibility policy and operating procedures before real-world deployment.
- Review dependency vulnerabilities, secrets handling, backup/restore, incident response, and applicable legal obligations before launch.

## Testing and deployment

Use unit tests for domain rules and service behavior, Spring MVC/security tests for API authorization and validation, and PostgreSQL-backed integration tests for migrations, constraints, transactions, and concurrency. The final backend suite passes 44 tests across 11 suites with no failures, errors, or skips; frontend production build/lint pass. Tests cover JWT expiry/refresh/revocation, disabled-account access rejection, role restrictions, OTP expiry/lockout/single-use, transaction contention, admin filters/metrics, migrations, and ownership. Authenticated browser acceptance verified provider listing publication, recipient matching/request, reservation, partner acceptance, OTP pickup/delivery, and delivery confirmation against PostgreSQL. Admin summary, listing, and audit APIs were verified with a live local administrator. Dashboard aggregate queries operate over persisted history; V13 adds status, title-prefix, and time-filter indexes, but production-scale load tests were not run because data volume and performance thresholds are not agreed. Access-token validation checks account status and role in PostgreSQL on each protected request; benchmark this query before scaling. Keep API contract documentation in sync. Package backend, frontend, and PostgreSQL through reproducible deployment configuration; use environment-specific configuration and secret management. CI should run formatting/static checks, tests, and build; deployment should include migration review, health checks, observability, backup, and rollback planning.
