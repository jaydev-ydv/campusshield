# CampusShield

> A campus safety, incident-reporting, and emergency-response platform for students and campus responders.

CampusShield connects students with campus security and staff through an honest, privacy-first reporting workflow. Students can submit identified or anonymous safety/incident reports, attach evidence photos, trigger emergency SOS alerts, and track their reports. Responders and staff triage incoming incidents, inspect evidence, dispatch emergency teams, and manage case resolution lifecycles.

---

## Architecture Overview

```
React (TypeScript + Vite + Tailwind CSS + Leaflet)
   │
   ├─ Firebase Authentication (Web SDK)
   │     └─ ID Token (RS256 JWT)
   ▼
Spring Boot REST API (Java 21 + Maven)
   │
   ├─ Firebase Admin SDK (Cryptographic Token Verification & Storage)
   │     └─ Resolves verified Firebase UID & institutional email
   ▼
PostgreSQL (Multi-schema source of truth for identities, roles, reports, and cases)
   │
   ├─ identity.app_user (Role enforcement: student, security, icc, admin)
   ├─ core.report (Incident and concern records)
   ├─ core.campus_location (Campus locations and coordinates)
   ├─ core.case_status_history & core.case_assignment (Case lifecycle)
   └─ core.emergency_dispatch (Emergency dispatch)
```

### Core Security & Privacy Principles
1. **Separation of Authentication and Authorization**:
   - **Firebase** answers: *"Who is this user?"*
   - **PostgreSQL** answers: *"What is this user's role and permission?"*
2. **Server-Assigned Roles**: Self-registration always provisions a `student` account. Authority roles (`security`, `icc`, `admin`) are provisioned out-of-band in PostgreSQL.
3. **Student Privacy**: By database schema constraint (`ck_app_user_student_has_no_name`), student accounts carry `display_name = NULL`.
4. **Anonymous Reporting Integrity**: Anonymous reports create zero rows in `identity.report_attribution` and are tracked only via a one-time SHA-256-hashed access token (`X-Report-Token`).

---

## Technology Stack

### Backend (`backend-spring/`)
- **Language & Framework**: Java 21, Spring Boot 3.4.3 (Spring Web, Spring Data JPA, Spring Security)
- **Build Tool**: Maven (`pom.xml`)
- **Database**: PostgreSQL / Neon PostgreSQL (`spring.jpa.hibernate.ddl-auto=none` — maps directly to existing schemas/tables)
- **Auth & Storage**: Firebase Admin SDK (`9.4.3`) for authentication & Supabase Storage (private bucket) for evidence files

### Frontend (`frontend/`)
- **Framework**: React 19 + TypeScript + Vite
- **Styling**: Tailwind CSS v4
- **Maps**: Leaflet
- **Testing**: Vitest + React Testing Library + jsdom

---

## Quickstart

### 1. Prerequisites
- **Java 21** and **Maven**
- **Node.js 20+** and npm
- **PostgreSQL 15+** with the existing CampusShield multi-schema database

### 2. Run the Spring Boot Backend (`backend-spring/`)
Copy [backend-spring/.env.example](backend-spring/.env.example) values into your environment (PowerShell example):
```powershell
cd backend-spring
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/campusshield"
$env:SPRING_DATASOURCE_USERNAME="postgres"
$env:SPRING_DATASOURCE_PASSWORD="YOUR_PASSWORD"
$env:FIREBASE_PROJECT_ID="your-firebase-project-id"
$env:STORAGE_PROVIDER="supabase"
$env:SUPABASE_URL="https://YOUR_PROJECT_ID.supabase.co"
$env:SUPABASE_SECRET_KEY="YOUR_SUPABASE_SECRET_KEY"
$env:SUPABASE_BUCKET="campusshield-evidence"

.\mvnw.cmd spring-boot:run
```
The API listens on `http://localhost:8080`.

### 3. Run the React Frontend (`frontend/`)
Ensure `VITE_API_BASE_URL=http://localhost:8080/api/v1` is set in `frontend/.env`, then:
```powershell
cd frontend
npm install
npm run dev
```
The UI runs on `http://localhost:5173`.
