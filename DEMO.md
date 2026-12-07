# ZAQSA Hospital OS — Demo Environment Guide

This repository includes an idempotent demo seeding CLI for populating an isolated, fictional demonstration hospital (**Aarogya Demo Multispeciality Hospital**, slug `aarogya-demo`) without touching any existing tenant or real data.

---

## 1. Seeding & Resetting

Ensure Docker containers (`mysql`, `api-gateway`, `auth-service`, `patient-service`, `appointment-service`, `emr-service`, `ipd-service`, `lab-service`, `radiology-service`, `hr-service`, `billing-service`, `report-service`) are running and `.env` defines `MYSQL_PASSWORD`.

```powershell
# Onboard (on first run) and populate the demo hospital (safe to run multiple times)
$env:SUPERADMIN_PASSWORD = "<your-superadmin-password>"
npm run seed:demo

# Wipe ONLY the demo tenant (`aarogya-demo` where is_demo = 1) and rebuild cleanly from scratch
$env:SUPERADMIN_PASSWORD = "<your-superadmin-password>"
npm run seed:demo -- --reset
```

> **Safety guard:** `seed-demo.mjs` refuses to run when `NODE_ENV=production`, never creates demo logins in production, and `--reset` aborts unless `slug = 'aarogya-demo'`, `is_demo = 1`, and `tenant_id <> 1`.

---

## 2. Public Website URLs (`aarogya-demo`)

`PUBLIC_DEFAULT_TENANT_SLUG=aarogya-demo` is configured in `.env` so the root public portal serves **Aarogya Demo Multispeciality Hospital** directly (`/?hospital=zaqsa-demo` still opens Tenant 1 if needed).

- **Hospital Home:** `http://localhost:5173/` (or `http://localhost:5173/?hospital=aarogya-demo`, or port `3001` in Docker Nginx)
- **Specialties (12 departments):** `http://localhost:5173/departments`
- **Find a Doctor (16 fictional doctors + OPD timings):** `http://localhost:5173/doctors`
- **Branches & Locations (3 campuses):** `http://localhost:5173/locations`
- **Self-Registration & Get OPD Token:** `http://localhost:5173/token`
- **Live Queue Tracker:** `http://localhost:5173/track`
- **Waiting Room TV Display (example Dr. Ananya Mukherjee):** `http://localhost:5173/display/<doctorId>`

> **Out-of-hours demo setting:** `aarogya-demo` has `demo_ignore_session_hours = 1`, allowing token issuance during live demos even outside scheduled OPD hours (while still enforcing `CLOSED` sessions).

---

## 3. Staff Portal Credentials (Non-Production Only)

Sign in at **`http://localhost:5173/login`** using the **Hospital Tenant ID** printed at the end of `npm run seed:demo` (currently `6`) and default password **`Demo@2026!`** (overrideable via `DEMO_STAFF_PASSWORD`).

| Role | Username | Name |
| --- | --- | --- |
| Hospital Admin | `admin_aarogya` | Arindam Sen (Demo Admin) |
| Hospital Owner | `owner_aarogya` | Soumya Chatterjee |
| Medical Superintendent | `ms_aarogya` | Dr. Rituparna Banerjee |
| Reception | `reception_aarogya` | Pallabi Mondal |
| Doctor (Cardiology · Live `RUNNING` queue) | `dr_ananya_mukherjee` | Dr. Ananya Mukherjee |
| Doctor (Orthopaedics · `NOT_STARTED` queue) | `dr_imran_qureshi` | Dr. Imran Qureshi |
| Doctor (Neurology · `PAUSED` queue) | `dr_kavita_nair` | Dr. Kavita Nair |
| Doctor (Gastroenterology · `CLOSED` queue) | `dr_debashis_roy` | Dr. Debashis Roy |
| Nurse | `nurse_aarogya` | Anjali Das |
| Emergency | `emergency_aarogya` | Dr. Kunal Bose |
| OT Coordinator | `ot_aarogya` | Subhadeep Ghosh |
| ICU Staff | `icu_aarogya` | Nabanita Dey |
| Pharmacy | `pharmacy_aarogya` | Ritwik Pal |
| Laboratory | `lab_aarogya` | Tanushree Sarkar |
| Radiology | `radiology_aarogya` | Dr. Siddhartha Basu |

All 16 fictional doctors follow `dr_<first>_<last>` (e.g., `dr_rohan_bhattacharya`, `dr_sayan_ghosh`, `dr_subhajit_dutta`).

---

## 4. Sample Patient Credentials & Queue Reset

- **Live token tracking tests (`/track?hospital=aarogya-demo`):**
  - Token `05` (Now in Chamber, Dr. Ananya Mukherjee): UHID `NEW2026000005` / phone last 4 digits `1021`
  - Token `06` (Waiting · 1 ahead, Dr. Ananya Mukherjee): UHID `NEW2026000004` / phone last 4 digits `1020`
  - Token `13` (Skipped — recallable from Doctor Console): UHID `SLK2026000013` / phone last 4 digits `1013`
  - Reception lookup / EMR patient history: UHIDs `SLK2026000001`–`SLK2026000016` (phones ending `1001`–`1016`), `NEW2026000001`–`NEW2026000006` (`1017`–`1022`), `PRK2026000001`–`PRK2026000003` (`1023`–`1025`).
- **Restore queue snapshot during presentations:** Staff logged into `aarogya-demo` see a **`Reset demo queue`** button in **OPD Queue** (`/app/appointments`), which restores today's 4 doctor queue sessions (`RUNNING`, `NOT_STARTED`, `PAUSED`, `CLOSED`) and initial tokens immediately.
