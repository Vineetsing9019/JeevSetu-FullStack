# 🐾 JeevSetu: Animal Emergency SOS App (Full Stack)

[![CI](https://github.com/Vineetsing9019/JeevSetu-FullStack/actions/workflows/ci.yml/badge.svg)](https://github.com/Vineetsing9019/JeevSetu-FullStack/actions/workflows/ci.yml)
[![Pages](https://github.com/Vineetsing9019/JeevSetu-FullStack/actions/workflows/pages.yml/badge.svg)](https://vineetsing9019.github.io/JeevSetu-FullStack/)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.0-brightgreen)
![React 19](https://img.shields.io/badge/React-19-blue)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**JeevSetu** ("a bridge for life") helps hurt or sick animals on the road get help fast.
A traveller who sees an injured dog, cow, goat, bird, cat, horse or any other animal, but cannot stay,
takes a photo and sends an **SOS**. The live location is attached. People nearby see it in a list sorted by
distance, tap **"I'm going to help"**, post updates, take it to a vet and mark it **Safe**.
The app also shows the **nearest vet clinics** and helpline numbers.

Built with **React** (front end), **Java Spring Boot** (REST API) and **MySQL** (database).
Everything is free: maps are OpenStreetMap + Leaflet, the location comes from the browser, and the distance
is worked out in Java (Haversine formula). No paid API and no payments.

## 🌐 Live demo

**Website:** https://vineetsing9019.github.io/JeevSetu-FullStack/
**API:** https://jeevsetu-demo-api.onrender.com/api/ping

| Login | Email | Password |
|---|---|---|
| Admin | vineet@gmail.com | Vineet@123 |
| User | amit@gmail.com | Amit@123 |

Notes about the online demo:
- It runs on free hosting. The first visit after a quiet time can take **1 to 2 minutes** while the server wakes up
  (a yellow bar says so, the app keeps trying for 3 minutes, and the page fills in by itself).
- The free host blocks email, so in the online demo the **6-digit code is shown on the screen** when you register.
  On your own PC with a Gmail set up, the code goes to the real inbox.
- On the online demo the password of the sample accounts cannot be changed (everybody knows it), so nobody can
  lock the admin out. **Password reset is off for every account there**, because the demo cannot send emails and
  a reset code must never be shown on screen. Everything else works for accounts you register there.
- The online demo uses an in-memory database with the same sample data. It resets whenever the server restarts
  and **every night at 3:30 am**. Photos there can be up to 600 KB and the newest 50 are kept (5 MB on your own PC).
- More in [Limits of the free demo](#limits-of-the-free-demo).
- How it is hosted: the React site is on **GitHub Pages** (built by `.github/workflows/pages.yml`), and the
  Spring Boot API runs on **Render** (`render.yaml`, `jeevsetu-backend/Dockerfile`, profile `demo`).

<img src="docs/screenshots/home.png" alt="Home" width="260"> <img src="docs/screenshots/sos-page.png" alt="SOS page" width="260"> <img src="docs/screenshots/nearby.png" alt="Nearby" width="260">

---

## Table of contents
1. [Features](#features)
2. [Tech stack](#tech-stack)
3. [How it works](#how-it-works)
4. [Screenshots](#screenshots)
5. [Project structure](#project-structure)
6. [How to run](#how-to-run)
7. [Demo logins](#demo-logins)
8. [Real email OTP (Gmail)](#real-email-otp-gmail)
9. [Database tables](#database-tables) (with an ER diagram)
10. [Pages and routes (26)](#pages-and-routes-26)
11. [REST API](#rest-api)
12. [Validation](#validation)
13. [Business rules](#business-rules)
14. [More than CRUD](#more-than-crud)
15. [Security](#security)
16. [Tests](#tests)
17. [Limits of the free demo](#limits-of-the-free-demo)
18. [How I built this](#how-i-built-this)
19. [What I learned](#what-i-learned)
20. [Author](#author)

---

## Features

### Send an SOS in 4 short steps
1. **Photo**: take one with the camera, or pick one from the gallery (you can skip it).
2. **Animal**: Dog, Cat, Cow, Goat, Bird, Monkey, Horse, or type any other animal.
3. **Problem**: bleeding, hit by vehicle, can't walk, stuck ... The problem picks the **urgency**
   (Emergency or Needs help), and you can change it.
4. **Place**: the pin starts at your live location; drag it, tap the map, or type the address.

Then **"SOS sent!"** shows the SOS number (like `JS-1031`) and how many people nearby were alerted.
The step is kept in the address (`/report?step=2`), so the phone's back button goes back one step, and
closing the form asks "Discard this SOS?" first.

### Help an animal (like tracking an order)
- **Emergency list** near you: emergencies first, then the nearest. Choose the distance (2 to 50 km, or any).
- **Map view** of the same list with coloured pins.
- Each SOS has an order-style **tracker**: SOS sent → Someone is going → At the vet → Safe.
- One big button that changes with the step: **I'm going to help → I've reached → I took it to a vet → It's safe now**.
- **General first aid** tips for the problem, always ending with "contact a vet" (no medicine doses anywhere).
- **Timeline** of updates with photos, **WhatsApp share**, **Google Maps directions**.
- The SOS page **refreshes by itself every 30 seconds**, so the reporter sees "Amit is going" appear.
- **Notifications** (bell with a count): someone is going, reached, took it to a vet, marked it safe, a new SOS near you.

### More
- **Vet clinics** nearest first, with Govt / Private / NGO / Gaushala filters, a map and directions.
- **Helplines** (112, 101 and demo animal helplines), **First aid & help** page and a 3-question
  **"What should I do?"** check.
- **Report as fake**: users can flag a fake or copied SOS; the admin checks it.
- Works for guests too: a shared WhatsApp link opens the SOS without an account.

### For the admin
- Dashboard numbers (need help, being helped, safe, users) and the **"Reported as fake"** queue.
- Keep (it's real) or **Remove** with a reason (soft hide, nothing is deleted), and **Restore**.
- All SOS with Closed and Removed lists, block / unblock users, add / edit / delete clinics and helplines.

### Phone-first design
Simple phone-app look: one job and **one big main button per screen**, extra options behind the ⋯ button,
a bottom tab bar, big tap targets (44 px for small links), no text under 12.5 px. Colour = meaning:
red = emergency / needs help, amber = someone is going, blue = at the vet, green = safe.

---

## Tech stack

| Layer | Technology |
|---|---|
| Front end | React 19, Vite, React Router 7, React Hook Form, plain CSS (own design, no UI framework), Leaflet + react-leaflet (OpenStreetMap) |
| Back end | Java 17, Spring Boot 4, Spring Web MVC, Spring Data JPA (Hibernate) |
| Security | Spring Security, JWT (jjwt), BCrypt password hashing, Bucket4j rate limiting (per IP) |
| Background jobs | Spring `@Scheduled`: frees an SOS when the helper does not reach, closes old ones, puts the demo data back at night |
| Validation | Jakarta Bean Validation (`@NotBlank`, `@Pattern`, `@Size` ...) |
| Email | Spring Mail with Gmail SMTP (6-digit codes) |
| Database | MySQL 8 (photos are stored inside MySQL as LONGBLOB); schema built and versioned by Flyway migrations |
| Caching & health | Caffeine cache for hot reads (clinics, helplines), Spring Boot Actuator `/actuator/health`, request id in every log line + `X-Request-Id` header |
| Online demo | GitHub Pages (React, installable PWA that opens offline) + Render (Spring Boot, H2 in-memory, MySQL mode) |
| API docs | springdoc-openapi: OpenAPI 3.1 + Swagger UI, JWT "Authorize" button |
| Tests | JUnit 5, Mockito, AssertJ, Spring MockMvc (+ a Postman collection) |
| CI and DevOps | GitHub Actions (build + tests + Docker), Docker Compose (MySQL + API + site) |
| Build tools | Maven wrapper (back end), npm (front end) |
| IDE | Spring Tool Suite (STS) and VS Code |

---

## How it works

```mermaid
flowchart LR
    subgraph Browser["Browser (phone or laptop)"]
        UI["React 19 + Vite<br/>React Router, React Hook Form"]
        MAP["Leaflet + OpenStreetMap<br/>browser GPS"]
    end
    subgraph API["Spring Boot REST API"]
        SEC["Spring Security<br/>JWT filter, roles"]
        C["Controllers"]
        S["Services<br/>rules, Haversine"]
        R["Repositories<br/>Spring Data JPA"]
        SEC --> C --> S --> R
    end
    DB[("MySQL 8<br/>jeevsetu_db")]
    MAIL["Gmail SMTP<br/>OTP codes"]
    UI -- "HTTP + JSON<br/>Authorization: Bearer JWT" --> SEC
    MAP --- UI
    R -- "JPA / Hibernate" --> DB
    S --> MAIL
```

1. The user fills a form in React. React sends it to the API with `fetch` (the photo as `multipart/form-data`).
2. The **Controller** receives the request and checks the form (`@Valid`); the **Service** applies the rules.
3. The **Repository** (Spring Data JPA) reads or saves the rows in MySQL.
4. On login the API returns a **JWT token**. React keeps it and sends it with every request; a filter checks it,
   so the server keeps no session.
5. **"Near me"**: MySQL first returns only the SOS inside a small box around you (fast, it uses an index),
   then Java works out the exact km with the Haversine formula and sorts the list.

---

## Screenshots

| Welcome | Home | 1. Photo | 2. Animal |
|---|---|---|---|
| ![Welcome](docs/screenshots/welcome.png) | ![Home](docs/screenshots/home.png) | ![Photo](docs/screenshots/report-1-photo.png) | ![Animal](docs/screenshots/report-2-animal.png) |

| 3. Problem | 4. Place | SOS sent | SOS page |
|---|---|---|---|
| ![Problem](docs/screenshots/report-3-problem.png) | ![Place](docs/screenshots/report-4-place.png) | ![Sent](docs/screenshots/sos-sent.png) | ![SOS](docs/screenshots/sos-page.png) |

| First aid | Safe | Nearby | Nearby map |
|---|---|---|---|
| ![First aid](docs/screenshots/first-aid.png) | ![Safe](docs/screenshots/safe.png) | ![Nearby](docs/screenshots/nearby.png) | ![Map](docs/screenshots/nearby-map.png) |

| Vet clinics | Notifications | Admin home | Admin: reported as fake |
|---|---|---|---|
| ![Clinics](docs/screenshots/clinics.png) | ![Notifications](docs/screenshots/notifications.png) | ![Admin](docs/screenshots/admin-home.png) | ![Flagged](docs/screenshots/admin-flagged.png) |

On a laptop the app shows inside a phone frame:

![Desktop](docs/screenshots/desktop-sos-page.png)

---

## Project structure

```
JeevSetu-FullStack/
├── jeevsetu-backend/            Spring Boot project (open this in STS)
│   ├── pom.xml, mvnw            Maven wrapper (no Maven install needed)
│   ├── secret.properties.example
│   ├── Dockerfile               online demo image (Render)
│   └── src/main/java/com/jeevsetu/
│       ├── JeevSetuApplication.java   main class
│       ├── DemoData.java              sample data on the first start
│       ├── config/          security, JWT filter, CORS, one error handler
│       ├── controllers/     REST endpoints
│       ├── services/        business logic, OTP, email, GeoUtil (Haversine)
│       ├── repositories/    Spring Data JPA interfaces
│       ├── models/          JPA entities (tables) and enums
│       └── dto/             Forms.java (forms + rules) and Dtos.java (JSON sent back)
│   └── src/test/java/com/jeevsetu/   JUnit 5 + Mockito unit tests, MockMvc API tests
├── jeevsetu-frontend/           React project
│   └── src/
│       ├── App.jsx          all routes
│       ├── api.js           fetch helper (adds the JWT token, waits for the free server)
│       ├── rules.js         form rules (the same as Forms.java)
│       ├── ui.jsx, shell.jsx   shared pieces: buttons, rows, sheets, tracker, tab bar
│       ├── map.jsx, camera.jsx  Leaflet maps, the camera view
│       └── pages/           user pages + pages/admin
├── docs/                    API.md (the API contract), PLAN.md, postman/, screenshots/
├── docker-compose.yml       MySQL + API + React site (settings in .env, see .env.example)
├── render.yaml              Render blueprint for the online API
└── .github/workflows/       ci.yml (build, tests, Docker) and pages.yml (React site on GitHub Pages)
```

More detail: [back end README](jeevsetu-backend/README.md) · [front end README](jeevsetu-frontend/README.md) · [API](docs/API.md)

---

## How to run

### Quick start with Docker
Needs only Docker. It starts MySQL, the API and the React site together.
```bash
cp .env.example .env      # then put your own passwords and a JWT key in .env
docker compose up --build
```
- Site: **http://localhost:5176**
- API: **http://localhost:8086/api/ping**
- API docs (Swagger UI): **http://localhost:8086/swagger-ui.html**

The sample data and the [demo logins](#demo-logins) are added on the first start. Without a Gmail in `.env`,
the sign-up code is printed in `docker compose logs backend`.

### Run the tests
```bash
cd jeevsetu-backend
./mvnw test          # Windows: mvnw test
```
No MySQL needed: the API tests use the `demo` profile with an in-memory H2 database.

### Without Docker: what you need
- Java 17 or newer
- MySQL 8 running on `localhost:3306`
- Node.js 18 or newer
- Spring Tool Suite (STS) or Eclipse (or just a terminal)

### Step 1: Back end (STS)
1. **File → Import → Maven → Existing Maven Projects**, choose the `jeevsetu-backend` folder → **Finish**.
2. Copy `secret.properties.example` to `secret.properties` (same folder as `pom.xml`) and fill in:
   - `spring.datasource.password`: your MySQL root password (or set the `DB_PASSWORD` environment variable),
   - `app.jwt.secret`: a long random key (Git Bash: `openssl rand -base64 48`). **The app does not start without it**,
     because a key written in the code would be public on GitHub,
   - the Gmail address and App Password if you want real emails (see below).
3. Right-click `JeevSetuApplication.java` → **Run As → Spring Boot App**.
4. On the first start the app creates the `jeevsetu_db` database, the 9 tables and the sample data
   (10 users, 28 SOS, 15 clinics, 8 helplines). The console shows `JeevSetu: sample data ready`.

Without STS: `cd jeevsetu-backend` and then `./mvnw spring-boot:run` (Windows: `mvnw spring-boot:run`).
The API runs on **http://localhost:8086** (check: http://localhost:8086/api/ping).

### Step 2: Front end
```bash
cd jeevsetu-frontend
npm install
npm run dev
```
Open **http://localhost:5176** in the browser (on a phone in the same Wi-Fi: `http://<your PC's IP>:5176`).

### Settings you may want to change
| Setting | Where | Default |
|---|---|---|
| `app.seed-demo-data` | `application.properties` (env `SEED_DEMO_DATA`) | `true`. Set `false` for a real launch, so no sample accounts with known passwords are made |
| `app.otp.print-code` | `application.properties` | `true` on your PC: without Gmail the code is printed in the console. Always `false` on the online demo |
| `app.demo.show-code` | `application-demo.properties` | `true` only on the online demo (the code is shown on screen) |
| `app.rate-limit.enabled` | `application.properties` | `true`. The per-IP request limits (see [More than CRUD](#more-than-crud)); the tests turn it off where they need many calls |
| `app.mail.enabled` | `application.properties` | `true`. The tests set `false`, so a test run never sends a real email |

---

## Demo logins

Pattern: **Name → name@gmail.com → Name@123**

| Role | Email | Password |
|---|---|---|
| Admin | vineet@gmail.com | Vineet@123 |
| User | amit@gmail.com | Amit@123 |
| User | priya@gmail.com | Priya@123 |
| User | rohit, sneha, karan, pooja, neha, suresh, anjali @gmail.com | Name@123 |

The login screen also has **one-tap demo buttons**. The sample accounts are demo accounts, so the app never sends
them real emails. A new account registered with your own email gets real emails.

---

## Real email OTP (Gmail)

1. Use any Gmail account and turn on **2-Step Verification** (Google Account → Security).
2. Security → **App passwords** → app name `JeevSetu` → **Create**. Google shows a 16-letter password.
3. Put both in `secret.properties`:
   ```properties
   spring.mail.username=yourgmail@gmail.com
   spring.mail.password=abcd efgh ijkl mnop
   ```
4. Restart the back end and register with a real email. The 6-digit code arrives in the inbox (check spam the first time).

Without Gmail the app still works on your PC: the code is printed in the STS console.

> `secret.properties` is listed in `.gitignore`, so passwords and the JWT key are never pushed to GitHub.

---

## Database tables

Built and versioned by **Flyway** (the numbered SQL files in `src/main/resources/db/migration/`: `V1__baseline.sql`, `V2__…`). On MySQL the app runs with `ddl-auto=validate` (Hibernate only checks the tables match the entities, Flyway owns the schema); `baseline-on-migrate` lets an older pre-Flyway database adopt the migrations without losing data. The H2 demo and tests keep `ddl-auto=create` with Flyway off.

| Table | What it stores |
|---|---|
| `users` | name, email, BCrypt password, role (USER / ADMIN), phone, city, saved place, verified, active, wrong-password counter |
| `rescue_cases` | one SOS: animal, problem, urgency, status, place (lat/lng), photo id, reporter, helper, clinic, flags, version |
| `case_updates` | the timeline of an SOS (status lines and updates, with an optional photo) |
| `case_flags` | "reported as fake" (one per person per SOS) |
| `clinics` | vet clinics: type, area, address, phone, lat/lng, open 24x7 |
| `helplines` | helpline numbers by city ("All India" for everyone) |
| `photos` | the photo bytes (LONGBLOB, max 5 MB on your own MySQL; 600 KB on the online demo) |
| `notifications` | messages shown under the bell |
| `otp_codes` | email, 6-digit code, purpose, expiry time, wrong tries |
| `flyway_schema_history` | Flyway's own record of which migrations have run |

```mermaid
erDiagram
    USERS ||--o{ RESCUE_CASES : "reports (reporter_id)"
    USERS ||--o{ RESCUE_CASES : "helps (helper_id)"
    CLINICS ||--o{ RESCUE_CASES : "taken to (clinic_id)"
    RESCUE_CASES ||--o{ CASE_UPDATES : "timeline (case_id)"
    RESCUE_CASES ||--o{ CASE_FLAGS : "reported as fake (case_id)"
    USERS ||--o{ CASE_UPDATES : "writes (user_id)"
    USERS ||--o{ CASE_FLAGS : "flags (user_id)"
    USERS ||--o{ NOTIFICATIONS : "gets (user_id)"
    PHOTOS ||--o| RESCUE_CASES : "photo_id"
    PHOTOS ||--o| CASE_UPDATES : "photo_id"
    USERS {
        bigint id PK
        string email UK
        string password "BCrypt hash"
        string role "USER or ADMIN"
        double latitude
        double longitude
    }
    RESCUE_CASES {
        bigint id PK
        bigint reporter_id FK
        bigint helper_id FK "null until someone goes"
        bigint clinic_id FK "null until at the vet"
        bigint photo_id "plain id, no JPA link"
        string status "OPEN GOING AT_VET SAFE CLOSED"
        double latitude
        double longitude
        bigint version "optimistic lock"
    }
    CASE_UPDATES {
        bigint id PK
        bigint case_id FK
        bigint user_id FK
        string type "UPDATE or STATUS"
        bigint photo_id
    }
    CASE_FLAGS {
        bigint id PK
        bigint case_id FK "unique with user_id"
        bigint user_id FK
    }
    CLINICS {
        bigint id PK
        string type "GOVT PRIVATE NGO GAUSHALA"
        double latitude
        double longitude
    }
    PHOTOS {
        bigint id PK
        longblob data
    }
    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
    }
```

`helplines` and `otp_codes` stand alone (no foreign keys), so they are only in the table above.

Relations: a **User** reports many **SOS** and helps many **SOS**; an **SOS** has many **updates** and **flags** and
may be taken to one **Clinic**. Indexes: `rescue_cases (removed, status)`, `(latitude, longitude)`,
`users (latitude, longitude)`, `otp_codes (email, purpose)`.

SOS status: `OPEN → GOING → AT_VET → SAFE`, or `OPEN → CLOSED`. `GOING → OPEN` again if the helper can't go, or
by itself when the helper does not reach in 60 minutes. An SOS that stays open with no change for 7 days is closed
by the server with the reason `EXPIRED`.

---

## Pages and routes (26)

| Who | Page | Route |
|---|---|---|
| Guest | Welcome (3 slides) | `/welcome` |
| Guest | Log in (with demo buttons) | `/login` |
| Guest | Create account | `/register` |
| Guest | Verify email (6-digit code) | `/verify` |
| Guest | Forgot password | `/forgot` |
| Guest | Reset password | `/reset` |
| Everyone | SOS page (tracker, map, first aid, timeline) | `/case/:id` |
| Everyone | Vet clinics | `/clinics` |
| Everyone | One clinic | `/clinics/:id` |
| Everyone | First aid & help | `/help` |
| Everyone | What should I do? (3 questions) | `/help/check` |
| Everyone | Helplines | `/helplines` |
| User | Home (report button, my SOS, need help near you) | `/` |
| User | Report an animal (4 steps) | `/report?step=1..4` |
| User | SOS sent! | `/sent/:id` |
| User | My SOS (I reported / I'm helping) | `/mine` |
| User | SOS near you (list or `?view=map`) | `/nearby` |
| User | Notifications | `/notifications` |
| User | Profile (location, radius, links) | `/profile` |
| User | Edit profile | `/profile/edit` |
| User | Change password | `/profile/password` |
| Admin | Admin home (numbers + reported as fake) | `/` |
| Admin | All SOS (with Closed and Removed) | `/nearby` |
| Admin | Reported as fake | `/admin/flagged` |
| Admin | Users (search, block) | `/admin/users` |
| Admin | Clinics (add, edit, delete) | `/admin/clinics` |
| Admin | Helplines (add, edit, delete) | `/admin/helplines` |
| Everyone | Not found | any other address |

---

## REST API

All endpoints start with `/api`. The full contract with every JSON shape is in [docs/API.md](docs/API.md).

| Area | Endpoints |
|---|---|
| Health | `GET ping` |
| Auth | `POST auth/register`, `auth/verify-email`, `auth/resend-code`, `auth/login`, `auth/forgot-password`, `auth/reset-password` |
| Me | `GET/PUT me`, `PUT me/password`, `PUT me/location` |
| SOS (read) | `GET cases?lat&lng&status&radiusKm&animal`, `cases/counts`, `cases/my`, `cases/helping`, `cases/{id}`, `stats` |
| SOS (send) | `POST cases` (multipart: fields + `photo`) |
| Help steps | `PUT cases/{id}/help`, `/reached`, `/release`, `/at-vet`, `/safe`, `/close`, `POST cases/{id}/updates`, `POST cases/{id}/flag` |
| Photos | `GET photos/{id}` (the bytes from MySQL) |
| Clinics, helplines | `GET clinics?lat&lng&type`, `clinics/{id}`, `helplines?city` |
| Notifications | `GET notifications`, `notifications/count`, `PUT notifications/seen` |
| Admin | `GET admin/stats`, `admin/cases`, `admin/cases/flagged`, `admin/cases/{id}/flags`, `PUT admin/cases/{id}/keep`, `/remove`, `/restore`, `GET admin/users`, `PUT admin/users/{id}/toggle-active`, `POST/PUT/DELETE admin/clinics`, `POST/PUT/DELETE admin/helplines` |

**API docs:** run the back end and open **http://localhost:8086/swagger-ui.html** (OpenAPI JSON: `/v3/api-docs`).
Log in with `POST /api/auth/login`, press **Authorize** and paste the token to try the endpoints that need a login.
A [Postman collection](docs/postman/JeevSetu-API.postman_collection.json) with tests is in `docs/postman/`: **48 requests, 50 checks**
(error format, who sees whose phone number, the full help flow, admin rules, the rate limit). It comes with two environments,
`JeevSetu-local` (http://localhost:8086) and `JeevSetu-online-demo` (the Render API):
`postman collection run docs/postman/JeevSetu-API.postman_collection.json -e docs/postman/JeevSetu-local.postman_environment.json`.
The last folder uses up the login limit on purpose, so wait a minute before running it again.

<img src="docs/screenshots/swagger-ui.png" alt="Swagger UI of the JeevSetu API" width="800">

Errors come back as problem JSON (RFC 9457, `Content-Type: application/problem+json`) with `title`, `status`, `detail`
and `message`; the text to show the user is in `message` (the same as `detail`):
`{ "title": "Conflict", "status": 409, "detail": "Priya is already going to help. Thank you!", "message": "Priya is already going to help. Thank you!" }`.
Status codes: 400 (form), 401 (log in again), 403 (not allowed), 404, 409 (wrong step, or two people changed the same
SOS at once), 413 (photo too big), 429 (too many requests or tries, with a `Retry-After` header).

---

## Validation

Every form is checked **twice**: in the browser (React Hook Form, rules in `jeevsetu-frontend/src/rules.js`), so the
error shows under the field at once, and again on the server (Jakarta Bean Validation with `@Valid`, rules in
`jeevsetu-backend/src/main/java/com/jeevsetu/dto/Forms.java`), so wrong data is refused even from Postman.
Both sides use the same patterns and the same words.

| Field | Rule | Message |
|---|---|---|
| Name | letters, spaces and dots, 2 to 40 | Name must be 2-40 letters. |
| Email | `name@domain.com`, max 60 | Enter a valid email. |
| Mobile | 10 digits starting with 6, 7, 8 or 9 | Enter a 10-digit mobile number. |
| City | letters, 2 to 40 | City must be 2-40 letters. |
| Password | 8 to 20, with upper case, lower case, a number and a symbol | Password must be 8-20 characters with upper case, lower case, a number and a symbol. |
| Confirm / new password | must match / must be different from the old one | Passwords do not match. |
| Code | exactly 6 digits | Enter the 6-digit code. |
| Animal, problem, urgency, close reason, clinic type | only the allowed values | Choose a valid option. |
| Other animal name | letters, 2 to 40 | Animal name must be 2-40 letters. |
| Place | latitude -90..90 and longitude -180..180 | Pick the place on the map. |
| SOS note / safe note | up to 300 characters | Note can be up to 300 characters. |
| Address / landmark | up to 200 / up to 80 characters | |
| Update text | 2 to 500 characters | Write 2-500 characters. |
| Clinic name (at the vet) | 2 to 100 characters | |
| Fake-report reason | up to 200 characters (optional) | |
| Remove reason (admin) | 3 to 200 characters | Write a reason (3-200 characters). |
| Clinic form (admin) | name 3-80, area 2-40, address 5-200, city, phone | |
| Photo | JPG, PNG or WEBP (checked by the first bytes of the file), max 5 MB (600 KB on the online demo) | Photo must be a JPG, PNG or WEBP image. |

Login always says **"Wrong email or password."**, for a wrong password and for an unknown email.

---

## Business rules

- One user can have at most **5 open SOS**. The reporter can't be the helper or report their own SOS as fake.
- Only **one helper** per SOS. If two people tap "I'm going" at the same moment, the first one wins and the second
  gets "Someone else just changed this SOS. Please refresh." (a `@Version` number check, optimistic locking).
- Order of every action check: removed? → right step? → right person? Wrong step = **409** with a plain reason.
- "New SOS near you" goes to users whose saved place is within **10 km**; the admin hears about every SOS.
- Nearby lists show **other people's** SOS; your own are on Home and in My SOS. So Home, the Nearby tab badge
  and the Nearby "Need help" segment always show the same number.
- Remove is a soft hide with a reason; the reporter is told. A removed or restored SOS counts as checked
  and does not go back to the "Reported as fake" list.
- OTP: 6 digits, valid for **10 minutes**, a new code only after **60 seconds**, at most **5 wrong tries**.
- A helper who does not tap "I've reached" within **60 minutes** is released and the SOS is open again; both people are told.
- An SOS that is still open with no change for **7 days** is closed by the server (`EXPIRED`).
- While a rescue is on (Going or At the vet), the reporter and the helper see **each other's name and phone**.
  Nobody else sees a phone number, and it disappears again when the rescue ends.

---

## More than CRUD

The parts of this project that go beyond saving and listing rows, and where each one lives:

| What | How | Where |
|---|---|---|
| Rate limiting | Bucket4j token buckets per IP: login 10 a minute, sign-up and code requests 5 per 10 minutes, new SOS 5 per 10 minutes, everything else 120 a minute. Over the limit: 429 with `Retry-After` | `config/RateLimitFilter.java` |
| Scheduled jobs | Every 5 minutes: release a helper who did not reach in 60 minutes, close an SOS untouched for 7 days. Every night: put the demo data back | `services/CaseTimeoutJob.java`, `DemoData.java` |
| First helper wins | `@Version` on the SOS row (optimistic locking). Two taps at the same moment: one succeeds, the other gets a clear 409 | `models/RescueCase.java`, `GlobalExceptionHandler.handleSameTime` |
| Contact card | The reporter and the helper see each other's phone only while the rescue is on | `services/CaseMapper.contact` |
| One error format | Every error is an RFC 9457 `ProblemDetail`, made in one place | `config/GlobalExceptionHandler.java` |
| Near me | A bounding-box query on an index first, then the exact Haversine distance in Java | `services/GeoUtil.java`, `CaseService.loadNear` |
| Works offline | Installable PWA: the app shell and the help pages open without a network, and the last lists are kept | `jeevsetu-frontend/public/sw.js`, `src/pwa.js`, `src/api.js` |
| Demo safety | On the public demo nobody can lock out, change or see private details of other people's accounts, and the sample data comes back every night | `DemoData.java`, `AuthService.stopResetOnDemo`, `DemoSafetyTest` |

---

## Security

- Passwords are stored as **BCrypt** hashes. Login returns a **JWT** (valid 7 days), checked on every request.
- The JWT signing key is **never in the code**: it comes from `JWT_SECRET` (Render makes a random one) or from
  the git-ignored `secret.properties`. Without a key the app refuses to start.
- **After a password change or reset, every old login token stops working** (for example on a lost phone);
  the phone that changed it gets a new token. Blocked users are logged out at once.
- **5 wrong passwords in a row → wait 10 minutes** ("Too many tries. Try again in 10 minutes.").
- Sign-up never overwrites an account that has a valid code waiting, so nobody can put their own password
  on someone else's email before they enter the code.
- Role-based access: `/api/admin/**` is for the admin only (403 for others, 401 without a token).
- Photos of an SOS the admin removed are hidden from everyone except its reporter and the admin.
  Photos are cached privately for 1 day only.
- Phone numbers and addresses of users are never shown on public screens.
- Codes and email addresses are never written to the online server's logs; no password is printed anywhere.
- CORS allows only the React app's addresses. One `@RestControllerAdvice` returns clear messages, never a stack trace.
- Trade-off I chose: registering an email that already has an account answers "An account with this email already
  exists". That tells someone the email is used, but it is much clearer for real users. Forgot password and
  "send a new code" give the same answer for every email.

---

## Tests

**Back end (runs on every push in [GitHub Actions](https://github.com/Vineetsing9019/JeevSetu-FullStack/actions/workflows/ci.yml)):**
`cd jeevsetu-backend && ./mvnw test`

| Test class | Tests | What it checks |
|---|---|---|
| `CaseServiceTest` | 20 | SOS steps help, reached, release and close: the right status change, 403 for the wrong person, 409 for the wrong step or a removed SOS, 404, the auto-release time (`releaseAt`) |
| `CaseRulesTest` | 13 | SOS rules: input checks, the duplicate "same animal, same spot within an hour" guard, at most 2 "going" per person, who may post or delete a timeline update |
| `ApiSecurityTest` | 9 | Public reads, 401 without a token, 403 on admin pages for a user, login errors, the help flow over HTTP, 400 messages without stack traces, security response headers |
| `GeoUtilTest` | 8 | Haversine distance (known values, both directions), the nearby search box, rounding, unknown places |
| `EdgeCasesTest` | 8 | Edge cases across the API: odd input, boundary values, paging limits and error shapes |
| `DemoSafetyTest` | 7 | Online demo rules: password reset is off, the sample admin can never be locked out, the admin sees masked details of visitors, sample data is protected, the auto-release job, the nightly reset |
| `RateLimitTest` | 6 | The per-IP limits for login, code requests and reads (429 after too many), using the real client IP behind a proxy |
| `PhotoServiceTest` | 6 | The demo photo rules: the 600 KB limit, only the newest 50 visitor photos are kept, nothing is deleted under the limit |
| `AuthFlowTest` | 6 | Sign-up with the code, expired and wrong codes, the 5-wrong-passwords lock (never for sample accounts on the demo), who sees the contact card over HTTP |
| `CaseTimeoutJobTest` | 4 | The scheduled job: a helper who does not reach is released at `releaseAt`, an SOS with no change for 7 days is closed (EXPIRED) |
| `NormalModeTest` | 3 | Real-email mode (demo switch off): no code is shown on screen for sign-up or forgot password, and the admin sees full details |
| `CaseMapperContactTest` | 3 | The contact card: reporter and helper see each other's phone only while the rescue is on, nobody else does |
| `LoginGuardTest` | 2 | The login lock counts per email **and** IP, so a stranger cannot lock a real user out |
| `FirstHelperWinsTest` | 2 | Two people tap "I'm going" at the same moment: the first one wins (optimistic locking), the second gets 409 |

**97 tests in 14 classes** (JUnit 5, Mockito and Spring MockMvc on an in-memory H2 database, so no MySQL is needed).
The CI workflow also builds the React site and runs `docker compose build` + `up` to check the whole stack starts.

**API (Postman):** [48 requests with 50 checks](docs/postman/), run with the Postman CLI against the local API or the online demo.

**Front end:** there is no automated front-end test suite in this repo. I check every screen by hand at phone size
(390 px, touch) and at laptop size (1280 px) before a release: sign-up with the code, the 4-step report with a photo,
a second user helping the SOS to Safe, notifications, clinics, profile, a guest opening a shared link and every admin screen.

---

## Limits of the free demo

The online demo costs nothing to run, so it has honest limits:

- **It sleeps.** The API runs on Render's free plan (512 MB memory, a small share of a CPU). After 15 minutes with
  no visitors it goes to sleep, and the next visit waits 1 to 2 minutes while it wakes up. The React site is on
  GitHub Pages and opens at once; it shows the last saved lists while the API wakes.
- **750 free hours a month** for the whole Render account, so the API is not kept awake on purpose.
  The app polls only while its tab is visible, so a forgotten background tab does not keep the server up.
- **The data is not kept.** The demo uses an in-memory H2 database (MySQL mode) with sample data. It comes back
  to the sample data on every restart and every night at 3:30 am.
- **No emails.** The free host blocks SMTP, so the sign-up code is shown on screen and password reset is off.
- **Smaller photos:** up to 600 KB each, and only the newest 50 visitor photos are kept (sample photos always stay).

A real launch needs MySQL (the default profile already uses it) and an always-on server with a mail account.

---

## How I built this

I built JeevSetu with **AI assistance** (Claude), and the commit history shows it. I do not hide that.

- **Mine:** the idea (help for hurt animals on the road), which features to build, the simple phone-first look with one
  main button per screen, the rule that everything must be free, and trying the app on my own phone and laptop.
- **With AI:** most of the code and the documents were written with Claude, step by step, from my instructions.
  The API contract in [docs/API.md](docs/API.md) was written first, and the front end and back end both follow it.
- **Learning from it:** [docs/VIVA.md](docs/VIVA.md) is my study sheet: the questions I expect about this project,
  short answers, and the exact file and method to open for each one.

---

## What I learned

- A layered REST API: Controller → Service → Repository, with DTOs and one error handler
- JPA entities, relations (`@ManyToOne`), indexes, `@Version` optimistic locking and Spring Data query methods
- Spring Security with JWT, BCrypt and role-based access; email OTP with Gmail SMTP
- Saving photos in MySQL (`@Lob` LONGBLOB) with `MultipartFile`, and checking the file type by its bytes
- Distance on a map with the Haversine formula, and a "bounding box" query so only nearby rows are read
- React Router, Context API, React Hook Form, Leaflet maps, browser geolocation and the camera
- A phone-first UI: one main button per screen, bottom sheets, a tab bar, big tap targets
- Rate limiting with token buckets, background jobs with `@Scheduled`, and one error format (`ProblemDetail`)
- What free hosting really means: cold starts, memory limits, and a demo that must stay safe for the next visitor

---

## Author

**Vineetsing Girase**
Java Full Stack Developer (fresher)

- GitHub: [Vineetsing9019](https://github.com/Vineetsing9019)
- Portfolio: [vineetsing9019.github.io](https://vineetsing9019.github.io)

This project was made as the final full stack project for my Java Full Stack course.
