# FeedConnect

FeedConnect is a full-stack surplus food redistribution platform connecting food providers with animal NGOs, individual feeders, and delivery partners. It streamlines food discovery, allocation, pickup, delivery, and utilization reporting through a secure, role-based system.

## Live Demo

- **Application:** https://feed-connect-alpha.vercel.app
- **Backend:** https://feedconnect.onrender.com
- **GitHub:** https://github.com/Sarthak07M/FeedConnect

## Key Features

- **Authentication & Authorization:** JWT authentication, refresh token rotation, BCrypt password hashing, and role-based access control.
- **Food Management:** Surplus food listings, recipient requirements, and automated listing expiration.
- **Smart Matching:** Rule-based food matching with distance-based discovery using the Haversine formula.
- **Transactional Allocation:** Pessimistic locking to prevent over-allocation and duplicate reservations.
- **Delivery Management:** Delivery assignments, OTP-verified pickup and delivery, and utilization reporting.
- **Interactive Maps:** Location selection and visualization using Leaflet and OpenStreetMap.
- **Notifications:** Persistent in-app workflow notifications.
- **Admin Dashboard:** User verification, platform analytics, workflow monitoring, and append-only audit logs.

## Technology Stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA |
| Frontend | React.js, Vite, Tailwind CSS |
| Database | PostgreSQL, Flyway |
| Security | JWT, BCrypt, HMAC-SHA256 |
| Maps | Leaflet, OpenStreetMap |
| DevOps | Docker, GitHub Actions |
| Deployment | Render, Vercel, Neon |

## System Architecture

FeedConnect follows a modular monolithic architecture with a layered Spring Boot backend, React frontend, and PostgreSQL database.

- Controller Layer — REST API endpoints
- Service Layer — Business logic and transaction management
- Repository Layer — Database operations
- Security Layer — Authentication and authorization

For detailed architecture and database design, see [Architecture Documentation](docs/ARCHITECTURE.md).

## User Roles

| Role | Responsibility |
|---|---|
| Food Provider | Publish surplus food and manage requests |
| Animal NGO | Discover and request food |
| Individual Feeder | Request food and report utilization |
| Delivery Partner | Manage food pickup and delivery |
| Administrator | Verify users and monitor platform activities |

## Testing & Deployment

- Automated backend unit and integration testing
- Database versioning using Flyway migrations
- Automated build, lint, and test workflows using GitHub Actions
- Dockerized backend deployed on Render
- React frontend deployed on Vercel
- Managed PostgreSQL database hosted on Neon

## Getting Started

### Prerequisites

- Java 21
- Node.js 22
- Docker and Docker Compose

### Installation

```bash
git clone https://github.com/Sarthak07M/FeedConnect.git
cd FeedConnect
```

Create a `.env` file using `.env.example` and configure the required credentials and secrets.

Start PostgreSQL:

```bash
docker compose up -d
```

Start the backend using PowerShell:

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE="development"
.\mvnw.cmd spring-boot:run
```

Start the frontend in a separate terminal:

```bash
cd frontend
npm ci
npm run dev
```

- Frontend: http://localhost:5173
- Backend: http://localhost:8080

## Disclaimer

FeedConnect is a portfolio and demonstration project. Real-world food redistribution requires professional animal food safety approval. Food listing publication is disabled in production until an approved safety policy is integrated.

## Author

**Sarthak Geete**

[GitHub](https://github.com/Sarthak07M)
