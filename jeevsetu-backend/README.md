# JeevSetu backend (Spring Boot 4, Java 17, MySQL)

REST API for JeevSetu, the animal emergency SOS app. The contract is in [../docs/API.md](../docs/API.md).
Main README: [../README.md](../README.md).

## Run locally (STS or terminal)
1. MySQL 8 running on `localhost:3306` (user `root`).
2. Copy `secret.properties.example` to `secret.properties` (git-ignored, next to `pom.xml`) and fill in:
   - `spring.datasource.password` (or set the `DB_PASSWORD` environment variable),
   - `app.jwt.secret`: a long random Base64 key, e.g. `openssl rand -base64 48`. There is **no default** in
     `application.properties` (it is on GitHub), so without a key the app does not start,
   - `spring.mail.username` / `spring.mail.password`: the Gmail address + App Password that send the codes.
3. STS: right-click `JeevSetuApplication.java` → Run As → Spring Boot App. Terminal: `./mvnw spring-boot:run`.
   The API runs on http://localhost:8086 (check `/api/ping`). The database `jeevsetu_db` and its 9 tables are
   created on the first start, and the sample data is added (10 users, 28 SOS, 15 clinics, 8 helplines).

Build a jar: `./mvnw -q -DskipTests package` → `target/jeevsetu-backend-1.0.0.jar`.

Logins: admin `vineet@gmail.com / Vineet@123`, users `amit@gmail.com / Amit@123` (also priya, rohit, sneha, karan,
pooja, neha, suresh, anjali with `Name@123`).

## Settings
| Property | Default | What it does |
|---|---|---|
| `app.seed-demo-data` | `true` (env `SEED_DEMO_DATA`) | add the sample data to an empty database; set `false` for a real launch |
| `app.otp.print-code` | `true` here, `false` in the demo profile | without Gmail, print the code in the console (your PC only) |
| `app.demo.show-code` | `false` here, `true` in the demo profile | send the code back as `devCode` so the demo shows it on screen |
| `app.jwt.secret` | none | the JWT signing key (env `JWT_SECRET` or `secret.properties`) |

## Online demo (Render)
`Dockerfile` + `../render.yaml` run the `demo` profile: an in-memory H2 database (MySQL mode) with the same sample
data on every start. Render's free plan blocks email, so the code is returned as `devCode` and shown on screen.
On the demo the sample accounts' passwords can't be reset or changed (everybody knows them).

## Code map
- `models/`: the 9 tables (users, rescue_cases, case_updates, case_flags, clinics, helplines, photos, notifications,
  otp_codes) and the enums. `RescueCase` has `@Version` (two people can't both become the helper) and indexes.
- `dto/Forms.java`: every form with its rules (`@Pattern`, `@Size` ...), the same rules as the React file
  `src/rules.js`. `dto/Dtos.java`: the JSON sent back.
- `services/`: the logic. `CaseService` = SOS lists and help steps, `GeoUtil` = Haversine distance and the
  "box" around a place, `AuthService` = sign-up, login (5 wrong tries → 10 minutes), reset, `PhotoService` =
  photos in MySQL (hidden when the SOS is removed), `CaseMapper` = rows to JSON (public screens show names only).
- `config/`: JWT login (`JwtTokenFilter` also refuses tokens made before a password change), who can open what
  (`SecurityConfig`), one error handler, and the "starting up" 503 until the sample data is ready.
- `DemoData.java`: the sample data, saved in one transaction. Its times are "now minus N hours", so the app
  always looks fresh.
