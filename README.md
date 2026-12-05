# ZAQSA Hospital OS — Backend & Database

Multi-tenant Hospital Operating System covering all **33 functional modules** from the ZAQSA Hospital OS Product Blueprint.

## Tech Stack
- **Java 21 / Spring Boot 3.3**: Auth, Patient, Appointment, EMR, IPD, Billing, Pharmacy, Lab (LIMS), Radiology (RIS/PACS), Inventory & Support, HR & Payroll
- **Python 3.12 / FastAPI**: AI Service (clinical drafts, drug interactions, automation rules), Report Service (PDF/Excel analytics)
- **Node.js 20 / Express**: API Gateway (JWT auth, rate limiting, routing), Notification Service (RabbitMQ → Email/SMS/Push)
- **MySQL 8.3 (InnoDB)**: Multi-tenant schema (`50+` tables, `25` sections)
- **Infrastructure**: Docker Compose, NGINX (TLS), Redis 7, RabbitMQ 3.13, MinIO (S3), Elasticsearch 8, Prometheus, Grafana

## Quick Start

```powershell
cd "D:\ML Projects\zaqsa-hospital-os"

# 1. Create environment file
Copy-Item .env.example .env

# 2. Start infrastructure & auto-initialize MySQL schema + seeds
docker compose up -d mysql redis rabbitmq minio elasticsearch

# 3. Build & start core stack (fits in ~1.8 GB RAM for 8 GB laptops)
docker compose up -d --build

# 4. Optional profiles for remaining modules (use on 16 GB+ machines or one profile at a time)
# docker compose --profile clinical-extended up -d --build   # IPD, Pharmacy, Lab, Radiology
# docker compose --profile erp up -d --build                 # Inventory, HR
# docker compose --profile observability up -d               # NGINX, Elasticsearch, Prometheus, Grafana
# docker compose --profile full up -d --build                # Everything

# 5. Run health smoke test (add -All if all profiles are running)
.\scripts\smoke-test.ps1
```

## Demo Credentials (Seeded via `002_demo_tenant.sql`)
- **Tenant**: `zaqsa-demo` (`tenant_id = 1`, Branch `MUM`)
- **Username**: `admin`
- **Password**: `Password@123`

## Service Ports

| Port | Service | Health / UI |
|---|---|---|
| `80` / `443` | NGINX Reverse Proxy | `https://localhost/health` |
| `8080` | API Gateway (Node.js) | `http://localhost:8080/health` |
| `8081` | Auth Service (Java) | `http://localhost:8081/actuator/health` |
| `8082` | Patient Service (Java) | `http://localhost:8082/actuator/health` |
| `8083` | Appointment Service (Java) | `http://localhost:8083/actuator/health` |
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

## Web Frontend, PWA & Android App (`frontend/`)

React 19 + TypeScript + Vite + Tailwind CSS v4 frontend covering all clinical, ERP, reporting, and organisation-admin modules, packaged with `vite-plugin-pwa` and Capacitor Android (`com.zaqsa.hospitalos`).

### Run Web App in Development
```powershell
cd "D:\ML Projects\zaqsa-hospital-os\frontend"
npm install
npm run dev
```
Open `http://localhost:5173` and sign in with `tenantId: 1`, `username: admin`, `password: Password@123`.

### Dockerized Frontend (Nginx + PWA on Port `3001`)
```powershell
cd "D:\ML Projects\zaqsa-hospital-os\frontend"
npm run build
cd "D:\ML Projects\zaqsa-hospital-os"
docker compose up -d --build frontend
```
Open `http://localhost:3001`.

### Desktop / Mobile PWA Preview & Install
```powershell
cd "D:\ML Projects\zaqsa-hospital-os\frontend"
npm run build
npm run preview -- --port 4173
```
Open `http://localhost:4173` in Chrome or Edge and choose **Install app** from the address bar.

### Sync & Open Capacitor Android Project
```powershell
cd "D:\ML Projects\zaqsa-hospital-os\frontend"
# For Android emulator, point VITE_API_BASE_URL=http://10.0.2.2:8080 in frontend/.env
npm run cap:sync
npx cap open android
```
