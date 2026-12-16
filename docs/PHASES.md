# Development Phases and Progress

**Current status:** Phases 0–12 are complete for local development review; Phase 13 has not started. Phase 10 authenticated provider, recipient, and delivery-partner browser workflows passed; Phase 11 admin monitoring APIs and dashboard data have been verified against PostgreSQL. PostgreSQL is running in Docker on host port `5433`.

## Progress checklist

- [x] Phase 0 documentation reviewed and approved.
- [x] Check installed runtimes and tools: Java 21.0.9, Node 22.19.0, npm 10.9.3, Docker 29.1.5, Docker Compose 5.0.1.
- [x] Generate Java 21 Spring Boot 4.2.0 backend with Maven Wrapper 3.10.2.
- [x] Configure PostgreSQL 17 Compose service, Flyway, initial schema migration, environment template, and root `.gitignore`.
- [x] Add foundation `config` and `health` packages, health API, and local CORS policy; no authentication or business modules.
- [x] Initialize React 19.3.1/Vite 8.4.3 and configure Tailwind CSS 4.3.5.
- [x] Verify backend packaging and focused unit tests: 2 passed, 0 failed.
- [x] Verify frontend production build and lint; Vite development server returned HTTP 200.
- [x] Validate Docker Compose configuration using `.env.example`.
- [x] Add GitHub Actions CI for Java 21 backend tests and Node 22 frontend install/build/lint.
- [x] Start PostgreSQL in Docker; container healthy and accepting connections on host port `5433` (container port `5432`).
- [x] Verify backend connects to PostgreSQL 17.12 and Flyway V1 applies successfully; `feedconnect` schema created.
- [x] Verify `/api/v1/health` and `/actuator/health` both return status `UP`.
- [x] Verify development CORS preflight allows `http://localhost:5173`; browser smoke check renders `Backend API: UP`.
- [x] Run CI-equivalent backend tests (2 passed), frontend `npm ci`, production build, and lint successfully.
- [x] Phase 1 approved; Phase 2 started.
- [x] Add user/account entities, repositories, role/status enums, and Flyway authentication migrations.
- [x] Implement registration/login, BCrypt, JWT access/refresh issuance, refresh rotation/revocation, current-user endpoint, RBAC, input validation, and login throttling.
- [x] Implement basic frontend authentication pages/state, protected routes, and role navigation.
- [x] PostgreSQL integration tests pass: 9 authentication/security tests plus 2 Phase 1 tests.
- [x] Verify browser registration/login, authenticated current-user retrieval, role-restricted navigation, and logout (HTTP 204); confirm tokens are not stored in localStorage.
- [x] Run full backend suite: 11 passed, 0 failures/errors; verify PostgreSQL migrations through V3.
- [x] Run frontend `npm ci`, production build, and lint successfully; local CI-equivalent commands passed.
- [x] Phase 3 approved; profile management work started without entering Phase 4.
- [x] Add forward-only Flyway V4 profile tables, role constraints, coordinate/capacity checks, and verification/account-status event history.
- [x] Implement owned profile view/update, role-specific profile data, computed completion, admin review queue, verification decisions, and authorized account activation/deactivation.
- [x] Revoke refresh tokens when administrators disable an account; prevent self-deactivation and role changes.
- [x] Add role-specific profile create/edit/view forms and an admin verification/account-status page.
- [x] Correct development CORS to permit profile PUT and admin PATCH preflights.
- [x] Verify profile create/view flows in the browser for FOOD_PROVIDER, ANIMAL_NGO, INDIVIDUAL_FEEDER, and DELIVERY_PARTNER; verified persistence on a profile reload.
- [x] Run full backend suite: 17 passed, 0 failures/errors; PostgreSQL/Flyway schema is at V4.
- [x] Run frontend production build and lint successfully; admin verification and status permissions covered by PostgreSQL integration tests.
- [x] Phase 3 approved; Phases 4–6 approved as a sequential implementation batch.
- [x] Add forward-only Flyway V5 food listing, suitability, and listing-event tables with quantity, coordinate, lifecycle, deadline, and discovery indexes.
- [x] Implement provider-owned listing drafts, edit, publish, withdraw, paginated list, listing snapshots of provider pickup location, and verification/ownership checks.
- [x] Add disclosure-only provisional eligibility; publishing is disabled by default and provisional mode is accepted only with the `development` profile. No veterinary threshold or safety claim is encoded.
- [x] Add scheduled expiration and durable listing lifecycle events.
- [x] Add provider listing create/edit/publish/withdraw frontend with safety limitations clearly displayed.
- [x] Verify Phase 4 against PostgreSQL 17.12 on host port 5433: `FoodListingIntegrationTest` **3 passed, 0 failures/errors**; Flyway validated/applied V5. Frontend production build and lint passed.
- [x] Add forward-only Flyway V6 recipient requirement, food request, and state-event tables with ownership, capacity, duplicate-request, and query indexes.
- [x] Implement verified recipient requirement create/update/availability, capacity checks, update history, paginated location-ranked discovery, and request creation/history.
- [x] Implement provider-side paginated incoming-request view. Requests remain `REQUESTED`; they do not reserve quantity before provider acceptance.
- [x] Use exact normalized animal-category/food-requirement tags and exact units. Distance is a deterministic haversine ordering (6371.0088 km earth-radius constant) with no configured radius; coordinates are not disclosed in discovery.
- [x] Add recipient requirements, nearby discovery, request-history screens and provider request inbox.
- [x] Verify Phase 5 against PostgreSQL 17.12 on host port 5433: `RecipientManagementIntegrationTest` **2 passed, 0 failures/errors**; Flyway validated/applied V6. Frontend production build and lint passed.
- [x] Add forward-only Flyway V7 transactional allocation tables, request/allocation events, status constraints, indexes, and one-allocation-per-request uniqueness.
- [x] Implement deterministic provider candidate matching, capacity/stock rechecks, accept/reject/cancel transitions, transactional reservation/release, and expiry reconciliation.
- [x] Add provider match-candidate, request decision, and recipient cancellation UI/API actions.
- [x] Verify Phase 6 PostgreSQL workflows: `FoodAllocationIntegrationTest` **5 passed, 0 failures/errors**, including concurrent stock and capacity contention, idempotent acceptance/cancellation, rejection, expiry, authorization, and matching. Flyway validated/applied V7.
- [x] Run full backend suite against PostgreSQL: **27 passed, 0 failures/errors**.
- [x] Run frontend production build and lint successfully.
- [x] Diagnose the previous launch: no active debug session or listener remained on port 8080. The Maven Wrapper starts the app when the development profile is set with `SPRING_PROFILES_ACTIVE=development`; the app connected to PostgreSQL and Flyway V7 without migration errors.
- [x] Verify `/api/v1/health` returns `{"status":"UP"}` from the Maven-launched backend.
- [x] Verify the live browser-to-backend workflow: register and verify test provider/recipient profiles; create/publish a provisional listing; save recipient requirements; discover and request food; accept the request; confirm `ACCEPTED` and `RESERVED` allocation in both role workspaces.
- [x] Mark Phase 6 complete after PostgreSQL tests, full suite, frontend build/lint, and live workflow passed.
- [x] Add forward-only Flyway V8 partner-availability, delivery-assignment, and assignment-event tables; backfill current reserved allocations into the open assignment queue.
- [x] Create one assignment atomically per accepted allocation; enforce verified partner ownership, one active assignment per partner, privacy-aware address disclosure, and transactional status transitions.
- [x] Add partner availability and assignment APIs/UI, provider/recipient delivery status, and admin pre-pickup reassignment.
- [x] Verify Phase 7 on PostgreSQL 17.12, Flyway V8: `DeliveryAssignmentIntegrationTest` **3 passed, 0 failures/errors**; existing `FoodAllocationIntegrationTest` **5 passed, 0 failures/errors** after V8.
- [x] Verify frontend production build and lint after delivery workspace changes.
- [x] Mark Phase 7 complete; no Phase 7 blocker remains.
- [x] Add forward-only Flyway V9–V11 OTP, utilization, audit, and Hibernate-compatible column migrations; preserve all applied migrations.
- [x] Implement purpose-bound pickup/delivery OTP issuance and verification, HMAC digests, 10-minute expiry, five-attempt and hourly issuance limits, and single-use challenges.
- [x] Gate pickup/delivery state changes on OTP verification; persist delivered quantity/proof notes and recipient utilization or unsuitability reports.
- [x] Add append-only audit records for OTP and utilization actions and database triggers protecting audit rows from update/delete.
- [x] Add partner OTP entry and delivered-quantity form; provider/recipient workspaces issue their respective codes and submit utilization reports.
- [x] Verify Phase 8 on PostgreSQL 17.12 with Flyway V11: `DeliveryAssignmentIntegrationTest` **5 passed, 0 failures/errors**; OTP expiry, invalid-attempt lockout, issuance limit, utilization, hashed storage, and append-only audit checks passed.
- [x] Verify the full backend suite: **32 passed, 0 failures/errors**; frontend production build and lint passed.
- [x] Mark Phase 8 complete for local development; stop before Phase 9.
- [x] Add forward-only Flyway V12 persistent in-app notifications with constrained event/resource types and recipient/unread indexes.
- [x] Add owner-scoped notification list, unread-count, and mark-read APIs; create notifications transactionally for request, assignment, delivery, utilization, verification, and account-status events.
- [x] Add Leaflet/OpenStreetMap map display, optional coordinate picker/geolocation, approximate recipient discovery markers, and authorized assigned-delivery maps.
- [x] Limit recipient map coordinates to two decimal places while retaining precise server-side distance calculation; keep exact delivery coordinates limited to authorized parties and disclose public tile-service usage.
- [x] Verify Phase 9 focused PostgreSQL tests: 8 passed, 0 failures/errors; Flyway V12 validated/applied. Full backend suite: 33 passed, 0 failures/errors.
- [x] Verify frontend production build/lint, frontend-origin health request (HTTP 200), and responsive login layout at 375px.
- [x] Mark Phase 9 complete for local development.
- [x] Implement Phase 10 dashboard/navigation refinements, role workspaces, loading/empty/error states, confirmation prompts, and frontend notification center.
- [x] Preserve authenticated user role data during automatic and manual token refresh.
- [x] Implement opt-in local administrator bootstrap, guarded to the `development` profile, with environment-only credentials, BCrypt storage, safe handling of existing accounts, and disabled-by-default configuration.
- [x] Verify bootstrap/authentication tests: **15 passed, 0 failures/errors** (6 bootstrap tests and 9 authentication integration tests).
- [x] Run the Maven Wrapper with the `development` profile; PostgreSQL 17.12 connected and Flyway V12 validated, with no pending migration.
- [x] Create and verify isolated local test profiles for FOOD_PROVIDER, ANIMAL_NGO, and DELIVERY_PARTNER; bootstrap flag was disabled after administrator creation.
- [x] Verify authenticated browser workflow: provider creates/publishes test-only listing; recipient discovers/matches and requests; provider accepts and reserves; partner accepts; pickup and delivery OTPs verify; delivery reaches DELIVERED.
- [x] Verify `/api/v1/health` and `/actuator/health` return `UP`; bootstrap/authentication tests pass (15 passed, 0 failures/errors).
- [x] Mark Phase 10 complete for local development; proceed to Phase 11.
- [x] Add forward-only Flyway V13 indexes for admin status/search/time-filtered monitoring queries.
- [x] Implement active-admin dashboard metrics, unit-grouped outcomes, filtered/paginated listing/allocation/delivery monitoring, and audit-event filtering.
- [x] Add responsive admin dashboard UI using live API data; keep private delivery addresses and listing ingredients out of monitoring DTOs.
- [x] Verify `AdminDashboardIntegrationTest`: **2 passed, 0 failures/errors**; Flyway V13 validated/applied on PostgreSQL 17.12.
- [x] Verify frontend production build/lint and live administrator login, summary, listing-page, and audit-page API requests.
- [x] Mark Phase 11 complete for local development; begin Phase 12 review.
- [x] Phase 12 finding: deactivated accounts' previously issued access JWTs remained valid until expiry. Access-token validation now checks current account status and role; focused authentication/admin tests pass (**12 total**, 0 failures/errors).
- [x] Reject JWT/OTP HMAC key reuse outside development; configuration tests cover rejection and distinct-key startup.
- [x] Review authentication, RBAC/resource ownership, OTP handling, secret/logging configuration, migration constraints/indexes, and admin query bounds; fix the audit query's untyped nullable time filters.
- [x] Run final backend suite: **44 tests across 11 suites, 0 failures/errors/skips**; run frontend lint and production build successfully.
- [x] Review Phase 11 dashboard and audit APIs live with the development administrator; verify `/actuator/health` and PostgreSQL/Flyway V13 startup.
- [x] Complete Phase 12 for local development review; leave Phase 13 unstarted.

**Blockers / launch prerequisites:** No local Phase 12 test blocker remains. Before production, define an OTP delivery channel and audit retention policy, configure a distinct OTP HMAC secret, obtain qualified animal-welfare/veterinary policy review (the `development` profile must never run in production), establish audited admin provisioning, and replace the in-memory login limiter before multi-instance deployment. Recipient labels are exact-match only; distance is ordered but not radius-filtered; units are exact-match only and reservation timeout is not implemented. Frontend tokens are memory-only and lost on reload. Performance thresholds and representative production-scale data are not defined, and per-request account-status validation has not been load-tested. These limitations block production sign-off.

**Next step:** Obtain owner decisions on production safety, OTP, audit, admin provisioning, and performance criteria. Phase 13 requires explicit approval and resolution of its documented dependencies.

## Phase plan

### Phase 0: Documentation and planning
- **Objectives:** Agree on product scope, initial architecture, requirements, phase gates, and unresolved decisions.
- **Tasks:** Inspect existing workspace; write README, PRD, architecture, phase plan, and repository instructions; identify assumptions and safety dependencies.
- **Dependencies:** Project brief and workspace inspection.
- **Testing/review:** Check file presence, internal links, consistency, scope, and that no application code or dependencies were introduced.
- **Completion:** Requested documentation exists; owner reviews and approves; launch-critical decisions have owners and follow-up. **Status: Complete; approved.**

### Phase 1: Project foundation and environment setup
- **Objectives:** Establish reproducible backend/frontend workspace and local infrastructure.
- **Tasks:** Confirm module/repository layout; scaffold Java 21 Spring Boot and React/Vite; configure Maven, PostgreSQL, Flyway, Docker Compose, environment configuration, formatting, and CI baseline.
- **Dependencies:** Explicitly approved Phase 0; repository layout, ports, stack, and local development assumptions confirmed. Production hosting decisions can be finalized before Phase 13.
- **Testing:** Clean builds, health check, database connection, initial migration, and CI smoke run.
- **Completion:** New developer can configure, start, migrate, and test the foundation using documented steps. **Status: Complete.** PostgreSQL/Flyway, backend health, browser frontend-to-backend connectivity, unit tests, frontend build/lint, and CI-equivalent local checks passed. No authentication or business modules were started.

### Phase 2: Authentication and authorization
- **Objectives:** Secure identity and role-protected API access.
- **Tasks:** Registration/login, password hashing, JWT lifecycle, role model, authorization policies, validation, global error handling, and security configuration.
- **Dependencies:** Phase 1; account/token decisions are documented in `docs/ARCHITECTURE.md`.
- **Testing:** Unit, PostgreSQL integration, API/security, negative authorization, token expiry/revocation, and credential handling tests.
- **Completion:** Protected endpoints enforce authenticated identity and role; frontend login/registration/refresh/logout work; PostgreSQL-backed tests and browser checks pass. **Status: Complete.** Verified 11 backend tests (including token expiry, refresh rotation/revocation, role restrictions, rate limiting, and migrations through V3), frontend build/lint, and browser registration/login/current-user/role-navigation/logout. Logout returned HTTP 204. CI-equivalent checks were run locally; hosted Actions was not run.

### Phase 3: User and profile management
- **Objectives:** Manage profiles and verification state for providers, recipients, partners, and admins.
- **Tasks:** Profile models/API, recipient animal/food needs and capacity, availability, verification submission/review, and resource authorization.
- **Dependencies:** Phase 2; decide verification evidence and review process.
- **Testing:** Validation, role/ownership, profile lifecycle, and persistence integration tests.
- **Completion:** Each role can manage only permitted profile data; verification state transitions are auditable. **Status: Complete.** Verified role/ownership validation, admin verification and account-status controls, Flyway V4 on PostgreSQL, 17 passing backend tests, frontend build/lint, and browser profile flows for provider, NGO, feeder, and delivery-partner roles.

### Phase 4: Food listing and safety management
- **Objectives:** Create trustworthy, time-bounded food listings.
- **Tasks:** Listing schema and lifecycle, quantity/unit, ingredients and storage details, deadline, eligibility policy integration, expiration handling, and provider ownership.
- **Dependencies:** Phase 3. A qualified-professional policy is required for real-world eligibility decisions; until approved, only disclosure-completeness checks may run under the development profile.
- **Testing:** Eligibility and lifecycle unit tests; API validation; database constraints; expiry and boundary cases.
- **Completion:** Provider ownership, listing lifecycle, required disclosures, expiry and pagination work; no unreviewed safety rule can publish outside development. **Status: Complete for development.** V5 and lifecycle APIs are applied/tested; focused PostgreSQL tests: 3 passed; frontend build/lint passed. Professional safety-policy approval remains a production blocker.

### Phase 5: Recipient management
- **Objectives:** Enable recipients to declare suitability requirements and operational capacity.
- **Tasks:** Animal categories, dietary/food requirements, location, capacity, availability, recipient verification gates, and update history.
- **Dependencies:** Phase 3; coordinate category and suitability vocabulary with qualified stakeholders.
- **Testing:** Validation, capacity updates, access control, and persistence tests.
- **Completion:** Verified recipients manage requirements and availability; discovery respects exact tags, exact units, location, deadline, and profile verification. **Status: Complete for development.** V6 is applied; PostgreSQL tests: 2 passed, including ownership, invalid capacity, updates, distance-based discovery, request duplicate prevention, and history. Frontend build/lint passed. Labels are user-defined and must not be interpreted as professional suitability guidance.

### Phase 6: Matching and food allocation
- **Objectives:** Find suitable recipients and reserve stock correctly.
- **Tasks:** Eligibility-first filters; documented deterministic ranking; distance policy; request/accept workflow; transactional reservation; cancellation/rejection quantity reconciliation.
- **Dependencies:** Phases 4 and 5; decide distance/ranking, units, reservation expiry, and cancellation rules.
- **Testing:** Rule tests, PostgreSQL integration tests, concurrent allocation/over-allocation tests, idempotency, and state-transition tests.
- **Completion:** Match candidates satisfy documented criteria and concurrent requests cannot reserve beyond available stock or recipient capacity. Automated PostgreSQL verification passed, including concurrent stock/capacity contention; full backend suite is 27/27 and frontend build/lint pass. Live provider-to-recipient browser workflow and health endpoint passed using Maven Wrapper startup. **Status: Complete for local development.**

### Phase 7: Delivery management
- **Objectives:** Coordinate pickup and delivery with a single active partner per assignment.
- **Tasks:** Assignment lifecycle, partner availability, accept/reject, pickup/destination details, reassignment, failed-delivery, and cancellation transitions.
- **Dependencies:** Phase 6; define assignment creation and reassignment policy.
- **Testing:** Authorization, state-machine, race/duplicate acceptance, cancellation, and transaction tests.
- **Completion:** Assignment states and partner ownership remain consistent under concurrent actions and failures. **Status: Complete for local development.** V8 applied; focused PostgreSQL integration tests: 3 passed, including race-safe acceptance, ownership, assignment rejection/reassignment, pickup/delivery/failure transitions, and cancellation. Phase 6 allocation tests remained 5/5 after the migration; frontend build/lint passed. Open assignments are created transactionally with accepted allocations, and pre-pickup reassignment is an explicit admin operation.

### Phase 8: OTP verification and audit logging
- **Objectives:** Verify handoffs and provide traceable state changes.
- **Tasks:** OTP challenge generation/storage/expiry/attempt limits, pickup and delivery confirmation, utilization reporting, append-only audit events, and sensitive-data redaction.
- **Dependencies:** Phase 7 complete. Local code delivery is authorized-caller only; define production delivery and audit retention before launch.
- **Testing:** Invalid/expired/replayed code cases, rate limiting, state transitions, digest storage, no-store responses, append-only audit enforcement, and sensitive-data logging review.
- **Completion:** **Status: Complete for local development.** V9–V11 applied; PostgreSQL-backed delivery/OTP integration tests: 5 passed; full backend suite: 32 passed; frontend build/lint passed. OTP digests are stored instead of codes; pickup and delivery transitions require their respective single-use codes; utilization and append-only audit paths are implemented. No OTP logging was added. Production channel, distinct secret, and retention remain launch prerequisites.

### Phase 9: Maps and notifications
- **Objectives:** Improve location discovery and communicate workflow events.
- **Tasks:** Leaflet/OpenStreetMap map display and location picking; owner-scoped persistent notifications for important workflow events; unread counts and read state.
- **Dependencies:** Phases 4–8. Use public OpenStreetMap tiles without geocoding; precise location exposure remains role-scoped.
- **Testing:** Coordinate validation/privacy and notification ownership/read behavior against PostgreSQL; validate tile attribution, frontend build, and CORS.
- **Completion:** **Complete for local development.** V12 notifications are persisted in the domain transaction; 8 focused PostgreSQL tests and the 33-test full suite pass. Recipient discovery coordinates are rounded for maps; authorized delivery parties receive exact assignment coordinates. Profile location picker and discovery/assignment maps compile; frontend build/lint and browser-origin health check pass. Public tile requests disclose the visible map area; geocoding, routing, and PostGIS are not included.

### Phase 10: Frontend development and integration
- **Objectives:** Deliver responsive role-specific product workflows.
- **Tasks:** Refine shared dashboard/navigation, provider listing, recipient discovery/request, partner assignment, notification center, status/loading/empty/error states, confirmations, and responsive presentation.
- **Dependencies:** API contracts from Phases 2–9; isolated verified test identities and the implemented local admin bootstrap are used for end-to-end verification.
- **Testing:** Bootstrap/authentication focused tests (15 passed); previously completed full backend suite (33 passed), frontend production build/lint, cross-origin health check, and 375px login-page layout passed. Authenticated browser critical paths for listing, matching, allocation, assignment, pickup OTP, delivery OTP, and delivery confirmation passed.
- **Completion:** **Complete for local development.** Role-specific authenticated browser workflows passed against the backend and PostgreSQL; no real food was created or represented by the test listing.

### Phase 11: Admin dashboard and analytics
- **Objectives:** Support operational review, moderation, incidents, and trustworthy impact reporting.
- **Tasks:** Verification queues, user/listing moderation, complaints/safety incidents, audit views, aggregate donation/delivery/utilization metrics.
- **Dependencies:** Phases 3–10; define admin roles, incident operations, metric definitions, and privacy thresholds.
- **Testing:** Admin authorization, audit coverage, aggregation correctness, and access/privacy tests.
- **Completion:** Admin monitoring, unit-compatible metrics, audit views, filters, pagination, and admin authorization pass integration and live API checks. **Status: Complete for local development.** V13 is applied; focused PostgreSQL integration tests: 2 passed; frontend build/lint and live authenticated dashboard APIs pass.

### Phase 12: Testing, security and performance review
- **Objectives:** Validate release readiness and address material risks.
- **Tasks:** Threat modeling, dependency and configuration review, authorization review, load/performance checks, backup/restore and failure testing, accessibility and safety-process review.
- **Dependencies:** MVP feature set implemented; production-like environment available.
- **Testing:** Full unit/integration/E2E suites, PostgreSQL concurrency tests, security checks, and agreed performance thresholds.
- **Completion:** Release-blocking local defects are resolved; security/performance findings and residual production risks are documented. **Status: Complete for local development review.** Full backend suite: 44 passed; frontend build/lint pass. Production sign-off remains blocked by unapproved safety and operational policies and missing performance thresholds.

### Phase 13: Deployment and CI/CD
- **Objectives:** Operate the application safely and reproducibly.
- **Tasks:** Production infrastructure, secrets management, CI/CD promotion gates, migration and rollback procedures, monitoring/alerts, backups, incident response, and runbooks.
- **Dependencies:** Phase 12 sign-off; hosting, jurisdiction, support ownership, and operational policies decided.
- **Testing:** Deployment rehearsal, health/rollback checks, restore drill, alert verification, and smoke tests.
- **Completion:** Approved release can be deployed, monitored, recovered, and supported using documented procedures.
