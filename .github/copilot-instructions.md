# FeedConnect repository instructions

- Read the relevant sections of `README.md`, `docs/PRD.md`, `docs/ARCHITECTURE.md`, and `docs/PHASES.md` before starting work. Check the current phase and dependencies in `docs/PHASES.md`.
- The planned stack is Java 21, Spring Boot, Spring Security, Spring Data JPA, Maven, PostgreSQL/Flyway, and React/Vite. Follow the modular-monolith design; do not introduce AI/ML.
- Implement matching only as documented deterministic rules; do not add learned scoring, predictive matching, or other AI/ML behavior.
- Keep controllers, services, repositories, entities, and DTOs separate. Put business rules in services/domain logic, validate API input, use consistent errors, and document REST contracts.
- Enforce authentication, role and resource-level authorization, least privilege, and secret hygiene. Never log credentials, JWTs, OTPs, or unnecessary personal data.
- Use transactions, database constraints, and appropriate concurrency control for allocations and assignment acceptance. Make state transitions explicit and auditable; test concurrency with PostgreSQL.
- Food eligibility rules require qualified animal welfare or veterinary review. Do not imply that all leftover food is safe or deploy unreviewed safety rules.
- Add focused unit and integration tests for changed behavior; run the narrowest relevant checks and report actual results without fabrication.
- Keep changes scoped to the approved phase. Do not begin a later phase without its prerequisites and required owner approval.
- After completing a task, update `docs/PHASES.md` checklist, current progress, blockers, and next steps. Do not claim features or tests that do not exist.
