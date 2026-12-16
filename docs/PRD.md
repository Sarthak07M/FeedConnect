# Product Requirements Document

**Status:** Phases 0–10 are complete for local development. Authenticated provider, recipient, and delivery-partner browser workflows have passed. Phase 11 admin dashboard and analytics work is in progress.

## Vision and objectives

Help providers redirect suitable surplus food to animal welfare recipients through a traceable, safe, and reliable process. The initial product should make listing, matching, allocation, delivery, and outcome confirmation understandable to each role.

Objectives:

- Reduce avoidable disposal of food that is suitable for the intended animals.
- Make recipient needs, capacity, and availability visible to the matching process.
- Track custody and status from listing through receipt and utilization.
- Protect users and animals through verification, eligibility rules, and incident reporting.

## Problem statement

Hostels, PGs, mess facilities, restaurants, and canteens can have surplus food that is discarded. Shelters, NGOs, and feeders may lack consistent food supplies. Informal coordination makes suitability, availability, pickup, and delivery difficult to verify.

## Target users

Food providers; verified animal NGOs and shelters; individual animal feeders; delivery partners and volunteers; and platform administrators.

## Functional requirements

1. Register and authenticate users; enforce role- and resource-level permissions.
2. Maintain user profiles and verification state; administrators review verification and manage account activation/deactivation.
3. Let providers create, update, publish, and withdraw listings with food details, quantity, location, and deadline.
4. Validate required listing details and food-safety eligibility before discovery or matching.
5. Let recipients describe animal categories, food requirements, capacity, location, and availability.
6. Discover and match eligible listings using suitability, distance, quantity, capacity, deadline, and availability.
7. Let recipients request food; reserve the requested quantity only when the verified provider accepts, without over-allocation.
8. Create delivery assignments on provider acceptance; let verified, available partners accept or reject them without double acceptance. Administrators may reassign only before pickup.
9. Track pickup and delivery, verify handoffs, and record recipient confirmation, utilization, or rejection.
10. Expire listings and handle cancellations, reassignment, notifications, complaints, and safety incidents.
11. Provide role-specific history and administrator views, including audit and impact data.
12. Show approximate pickup locations for recipient discovery, authorized assignment locations for delivery partners, and allow users to select profile coordinates on a map.

## Non-functional requirements

- **Security:** secure password handling, protected authentication tokens, least-privilege authorization, input validation, and no secrets in source control.
- **Integrity:** transactional state transitions, database constraints, and concurrency controls for reservations and assignment acceptance.
- **Reliability:** explicit failure states and auditable state changes; avoid silently reporting success when an operation fails.
- **Maintainability:** modular monolith, documented APIs, DTO validation, and clear separation of web, business, and persistence concerns.
- **Performance:** pagination and filtering for collection APIs; measure location-query needs before selecting geospatial extensions.
- **Privacy:** collect only necessary personal and location data, restrict access, and define retention before launch.
- **External map privacy:** disclose that OpenStreetMap receives requests for the visible map tiles; do not send exact private locations to discovery views or unauthorized users.
- **Accessibility and usability:** responsive, understandable role-specific flows; specific accessibility targets remain to be chosen.

## MVP scope

The MVP is planned to cover account and profile workflows, verification, food listing and eligibility, recipient needs and discovery, request/allocation, delivery assignment and status, handoff confirmation, basic in-app notifications/maps/history, and essential administrator operations. Exact launch geography, external notification channels, and verification procedures are open decisions.

Out of scope: human-food redistribution, payments, AI/ML, predictive matching, complex route optimization, and nonessential frontend animation.

## User stories

- As a provider, I can publish a time-limited listing with enough detail for a recipient to assess suitability.
- As a verified recipient, I can find eligible nearby food that matches my needs and remaining capacity.
- As a recipient, I can request an amount and receive a clear result without another request consuming the same stock.
- As a delivery partner, I can accept an available assignment and track pickup and delivery steps.
- As a recipient, I can confirm receipt and utilization or report that a donation is unsuitable.
- As an administrator, I can review verification and respond to safety or service incidents.

## Business rules

- Only active, unexpired, eligible listings can be matched or allocated.
- Listing eligibility must be based on a documented policy reviewed by qualified animal welfare or veterinary professionals. Platform checks do not replace professional judgment.
- A reservation cannot exceed the listing's remaining quantity or recipient capacity. A recipient request remains pending and does not reserve inventory until provider acceptance.
- Quantity comparisons require compatible units and recipient-specific capacity/requirement data; do not compare or aggregate incompatible units.
- Matching is deterministic and rule-based: exact normalized category/food labels and units, verified/available recipient and capacity, listing eligibility/stock/deadline, then haversine distance ordering. There is no maximum distance radius or unit conversion. Do not use AI/ML, learned scoring, or predictive matching.
- Allocation and assignment state transitions must be authorized, transactional, and auditable.
- Pickup and delivery use separate, purpose-bound, single-use OTP challenges. Local challenges expire after 10 minutes, allow at most five failed attempts, and are limited to five issuances per assignment and purpose per hour. This local issuance flow is not a production delivery channel.
- A delivery assignment can have at most one accepting partner at a time.
- Partner availability is changed to unavailable atomically on acceptance and restored on rejection, completion, failure, cancellation, or pre-pickup reassignment.
- Exact pickup and destination addresses are hidden from unassigned delivery partners and disclosed to the assigned partner after acceptance.
- Recipient discovery map coordinates are rounded to two decimal places; distance matching remains server-side and uses precise coordinates. Exact assignment coordinates are returned only to authorized delivery parties.
- Map tiles use attributed OpenStreetMap public tiles; the map viewport is disclosed through tile requests. Geocoding and route calculation are out of scope.
- An expired, withdrawn, or otherwise ineligible listing cannot receive a new allocation.
- Rejection does not reserve quantity. A recipient can cancel a pending request; a reserved allocation can be cancelled before its pickup deadline, releasing stock and capacity. Expiration marks requests and allocations expired without restoring expired stock.
- Unit conversion and reservation timeout are not implemented. Category-specific capacity uses exact normalized requirement labels and units; quantity tolerance is not implemented.

## Workflows

1. Provider registers, completes profile and verification, then publishes surplus food.
2. Platform validates listing fields and eligibility; eligible listings become discoverable.
3. Recipient completes profile, requirements, capacity, and availability; searches or receives matching listings.
4. Recipient requests a quantity; the request remains pending until provider acceptance atomically reserves stock and creates the allocation.
5. A delivery assignment is created with the allocation; one available partner accepts it. Admin reassignment is allowed only before pickup.
6. Partner collects and delivers food; purpose-bound OTPs verify pickup and delivery before state transitions.
7. Recipient confirms utilization or reports unsuitability; history and audit records are updated.

## Edge cases

- Listing expires, is withdrawn, or becomes ineligible during discovery or request.
- Concurrent requests compete for the last available quantity.
- Multiple pending requests may compete for the same stock or recipient capacity; provider acceptance rechecks both under locks and only valid requests are reserved.
- Recipient becomes unavailable or exceeds capacity before allocation.
- No delivery partner accepts; an accepted assignment is cancelled or abandoned.
- Duplicate request, acceptance, OTP submission, or status update is received.
- Pickup/delivery OTP is invalid, expired, or repeatedly attempted.
- Food quantity differs at handoff; recipient rejects food or reports a safety concern.
- Provider, recipient, or delivery partner cancels; food must be safely released, reassigned, or marked unavailable.
- Notification delivery fails; canonical workflow state must remain accurate.

## Acceptance criteria

- Unauthenticated or unauthorized users cannot access protected operations or other users' resources.
- Invalid or incomplete listing data is rejected with actionable validation errors.
- Ineligible and expired listings are excluded from matching and allocation.
- Concurrent allocations cannot reserve more than available quantity or recipient capacity; concurrent assignment acceptance cannot create two active assignees.
- Every implemented state transition has an authorized actor, valid prior state, and durable audit record.
- Pickup and delivery confirmation reject invalid or expired verification codes and do not advance state.
- Cancellation, rejection, and failure reconcile reservation and assignment state consistently.
- Paginated API responses, API documentation, automated tests, and operational configuration are available before MVP release.
- Safety rules and launch procedures have documented qualified-professional review before real-world deployment.

## Assumptions, constraints, and unresolved decisions

- Initial focus is animal welfare, not human consumption.
- Matching implementation uses exact labels/units and deterministic distance ordering; maximum radius, unit conversion, and reservation timeout remain product decisions.
- Launch region, jurisdictional requirements, recipient verification evidence, food safety policy, production OTP delivery channel, audit retention, support operations, and rollout scale need stakeholder decisions. Local OTP expiry is 10 minutes.
- Safety eligibility is not certified by this document; qualified professional review is a deployment prerequisite.
