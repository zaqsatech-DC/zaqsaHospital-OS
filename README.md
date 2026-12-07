# ZAQSA Hospital OS

Multi-tenant Hospital Operating System and multi-hospital public care portal covering **33 functional clinical, diagnostic, operational, and ERP modules** built for multi-branch hospitals and healthcare networks.

Every hospital onboarded onto **ZAQSA Hospital OS** receives both an isolated clinical/ERP workspace (`/app/*`) and a branded, tenant-scoped public website (`/`, `/doctors`, `/departments`, `/locations`, `/token`, `/track`, `/display`) carrying **"Handled & Powered by ZAQSA Hospital OS"** platform attribution.

---

## Key Capabilities

### Multi-Tenant Public Hospital Portals
- **Per-hospital URL routing**: Access any onboarded hospital portal via `/?hospital=<slug>` (for example `/?hospital=aarogya-demo` or `/?hospital=zaqsa-demo`), while configuring the root domain default (`/`) via `PUBLIC_DEFAULT_TENANT_SLUG` in `.env`.
- **Database-driven portal content**: Hospital hero copy, about story, branches, specialties, public doctor profiles, OPD consultation timings, logos, and `isDemo` disclaimer flags load dynamically from backend APIs.
- **Platform branding**: Every public hospital portal surfaces **Handled by ZAQSA Hospital OS** in the site header and **Handled & Powered by ZAQSA Hospital OS** in the footer.

### Real-Time OPD Queue & Token System (`004_queue_system.sql`)
- **Self-registration & UHID lookup (`/token`)**: Patients select a branch, department, and doctor to receive an atomic, session-scoped OPD token number and printable/QR check-in slip.
- **Live Queue Tracker (`/track`)**: Real-time token status (`WAITING`, `NOW_SERVING`, `SKIPPED`, `COMPLETED`) showing queue position and doctor session state.
- **Waiting Room TV Display (`/display` & `/display/:doctorId`)**: Auto-refreshing waiting-room display showing active chambers and called token numbers.
- **Staff Queue Console (`/app/appointments`)**: Doctor and reception workflows to start/pause/close sessions, call next, skip/recall tokens, and inspect per-doctor OPD schedules.

### Clinical, Diagnostic & ERP Suite
- **Clinical & Care Delivery**: Patient Registration (UHID generation), OPD Appointments & Queue, EMR (vitals, SOAP notes, diagnoses, prescriptions), IPD & Bed/Ward Management, Emergency, OT, ICU.
- **Diagnostics & Pharmacy**: Laboratory (LIMS), Radiology (RIS/PACS), Pharmacy & Dispensing.
- **Operations, Finance & Analytics**: Billing & Invoicing, Inventory & Support, HR & Biometric Attendance, Notification Service (RabbitMQ → Email/SMS/Push), AI Clinical Assistant (drafts & interaction checks), and Report Service (OPD/IPD/Revenue analytics & PDF/Excel exports).
- **Super Admin Console (`/app/super-admin`)**: Tenant onboarding, per-hospital module entitlements, and branding/domain configuration.

---

## Tech Stack

- **Frontend / PWA / Mobile (`frontend/`)**: React 19, TypeScript, Vite, Tailwind CSS v4, `vite-plugin-pwa`, Capacitor Android (`com.zaqsa.hospitalos`)
- **Java 21 / Spring Boot 3.3 Microservices**: `auth-service`, `patient-service`, `appointment-service`, `emr-service`, `ipd-service`, `billing-service`, `pharmacy-service`, `lab-service`, `radiology-service`, `inventory-service`, `hr-service`
- **Python 3.12 / FastAPI Services**: `ai-service`, `report-service`
- **Node.js 20 / Express**: `api-gateway` (JWT auth, RBAC, rate limiting, public tenant resolution & proxy routing), `notification-service`
- **Data & Infrastructure**: MySQL 8.3 (InnoDB multi-tenant schema + SQL migrations), Redis 7, RabbitMQ 3.13, MinIO / SeaweedFS S3, NGINX, Elasticsearch 8, Prometheus, Grafana

---

## Quick Start

```powershell
# Clone and enter the repository
git clone <your-company-repo-url>
cd zaqsa-hospital-os

# 1. Create environment and storage config files (never commit .env or s3.json)
Copy-Item .env.example .env
Copy-Item infrastructure\seaweedfs\s3.example.json infrastructure\seaweedfs\s3.json
# Edit .env and replace all <CHANGE_ME_...> values with strong unique credentials

# 2. Start infrastructure & initialize MySQL schema + baseline seeds
docker compose up -d mysql redis rabbitmq minio elasticsearch

# 3. Build & start core stack
docker compose up -d --build

# 4. Optional profiles for remaining modules (or run --profile full for all services)
# docker compose --profile clinical-extended up -d --build   # IPD, Pharmacy, Lab, Radiology
# docker compose --profile erp up -d --build                 # Inventory, HR
# docker compose --profile observability up -d               # NGINX, Elasticsearch, Prometheus, Grafana
# docker compose --profile full up -d --build                # Everything

# 5. Run health smoke test (add -All if all profiles are running)
.\scripts\smoke-test.ps1
```

---

## Showcase Demo Hospital (`aarogya-demo`)

An idempotent CLI seeder ([scripts/seed-demo.mjs](scripts/seed-demo.mjs)) populates an isolated fictional demonstration hospital (**Aarogya Demo Multispeciality Hospital**, slug `aarogya-demo`) with 3 branches, 12 departments, 16+ public doctors, OPD schedules, live queue sessions, sample patients, EMR encounters, lab/radiology orders, IPD beds, attendance logs, and invoices.

> **Safety guard:** `seed-demo.mjs` refuses to run when `NODE_ENV=production` and never modifies non-demo tenants.

```powershell
# Install root CLI dependency (mysql2)
npm install

# Onboard & seed the isolated demo hospital (non-production only)
$env:SUPERADMIN_PASSWORD = "<your-superadmin-password>"
npm run seed:demo

# Wipe ONLY the demo tenant (`is_demo = 1`) and re-seed cleanly
npm run seed:demo -- --reset
```

See **[DEMO.md](DEMO.md)** for full demo public URLs, role logins, sample patient UHIDs, and the live `"Reset demo queue"` workflow.

### Baseline Demo Tenant (`002_demo_tenant.sql`)
- **Tenant**: `zaqsa-demo` (`tenant_id = 1`, Branch `MUM`)
- **Username**: `admin` (rotate credentials immediately in any non-local environment; configure `SUPERADMIN_BOOTSTRAP_EMAIL` and `SUPERADMIN_BOOTSTRAP_PASSWORD` in `.env` when bootstrapping Super Admin access)

---

## Routing Multiple Hospitals

- **Query parameter routing**: Open any hospital portal on the same host via `https://your-domain.com/?hospital=<slug>`.
- **Default root portal**: Set `PUBLIC_DEFAULT_TENANT_SLUG=<slug>` (and/or `PUBLIC_DEFAULT_TENANT_ID`) in `.env` so `/` serves that hospital by default.
- **Custom subdomains in production**: In NGINX / reverse proxy, route `<slug>.your-domain.com` and preserve/pass `X-Hospital-Slug` or `?hospital=<slug>` to the frontend & gateway.

---

## Service Ports

| Port | Service | Health / UI |
| --- | --- | --- |
| `80` / `443` | NGINX Reverse Proxy | `https://localhost/health` |
| `3001` | Frontend (Nginx + PWA) | `http://localhost:3001` |
| `8080` | API Gateway (Node.js) | `http://localhost:8080/health` |
| `8081` | Auth Service (Java) | `http://localhost:8081/actuator/health` |
| `8082` | Patient Service (Java) | `http://localhost:8082/actuator/health` |
| `8083` | Appointment & Queue Service (Java) | `http://localhost:8083/actuator/health` |
| `8084` | EMR Service (Java) | `http://localhost:8084/actuator/health` |
| `8085` | IPD Service (Java) | `http://localhost:8085/actuator/health` |
| `8086` | Billing Service (Java) | `http://localhost:8086/actuator/health` |
| `8087` | Pharmacy Service (Java) | `http://localhost:8087/actuator/health` |
| `8088` | Lab Service (Java) | `http://localhost:8088/actuator/health` |
| `8089` | Radiology Service (Java) | `http://localhost:8089/actuator/health` |
| `8090` | Inventory Service (Java) | `http://localhost:8090/actuator/health` |
| `8091` | HR Service (Java) | `http://localhost:8091/actuator/health` |
| `8092` | Notification Service (Node.js) | `http://localhost:8092/health` |
| `8093` | AI Service (Python) | `http://localhost:8093/health` |
| `8094` | Report Service (Python) | `http://localhost:8094/health` |
| `3306` | MySQL 8.3 | — |
| `6379` | Redis 7 | — |
| `15672` | RabbitMQ Management | `http://localhost:15672` |
| `9001` | MinIO Console | `http://localhost:9001` |
| `9090` | Prometheus | `http://localhost:9090` |
| `3000` | Grafana | `http://localhost:3000` |

---

## Web Frontend, PWA & Android App (`frontend/`)

### Run Web App in Development
```powershell
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173` for the public portal or `http://localhost:5173/login` for the staff portal.

### Dockerized Frontend (Nginx + PWA on Port `3001`)
```powershell
cd frontend
npm run build
cd ..
docker compose up -d --build frontend
```

### Desktop / Mobile PWA Preview & Install
```powershell
cd frontend
npm run build
npm run preview -- --port 4173
```
Open `http://localhost:4173` in Chrome or Edge and choose **Install app** from the address bar.

### Sync & Open Capacitor Android Project
```powershell
cd frontend
# For Android emulator, point VITE_API_BASE_URL=http://10.0.2.2:8080 in frontend/.env
npm run cap:sync
npx cap open android
```
