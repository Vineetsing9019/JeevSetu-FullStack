# JeevSetu: viva study sheet

The 10 questions I expect most about this project. Each has a short answer in plain words and the file and
method to open while explaining it. Paths are from the repo root:
`B/` = `jeevsetu-backend/src/main/java/com/jeevsetu/`, `F/` = `jeevsetu-frontend/src/`.

How to use it: read the answer, open the file, and trace the named method line by line until I can say each
line out loud without reading the answer.

---

## 1. Walk me through a request that needs a login

- React sends `Authorization: Bearer <token>` with every call.
- `JwtTokenFilter.doFilterInternal` runs before the controller. It reads the token, checks the signature and
  the expiry with `JwtTokenUtil`, then loads the user by the email inside the token.
- If the user exists, is active and the token is not older than the last password change, the filter puts
  the user in Spring's `SecurityContext`. Then `SecurityConfig` decides: `/api/admin/**` needs `ROLE_ADMIN`.
- No valid token gives 401; a valid token with the wrong role gives 403.

Open: `B/config/JwtTokenFilter.java` (`doFilterInternal`), `B/config/JwtTokenUtil.java` (`generateToken`,
`getEmail`), `B/config/SecurityConfig.java`.

## 2. Why is the session STATELESS and CSRF turned off? Where does React keep the token?

- STATELESS: the server keeps no session. Every request proves itself with the JWT, so any server copy can
  answer and nothing is lost on a restart.
- CSRF attacks use cookies that the browser sends by itself. This API uses no cookies; the token is added by
  my own JavaScript in a header, so another site cannot make the browser send it. That is why CSRF
  protection is not needed here.
- React keeps the token and the user in `localStorage`, so a refresh keeps you logged in. The honest
  trade-off: a script injected into the page could read it, so the app never renders user text as HTML.

Open: `B/config/SecurityConfig.java` (`csrf(...)`, `sessionManagement(...)`), `F/auth.jsx`, `F/api.js`.

## 3. How does a token stop working after a password change or a block?

- A JWT cannot be "deleted", so the server checks two things on every request.
- The user row has `passwordChangedAt`. `madeBeforePasswordChange` compares it with the token's `issuedAt`:
  an older token is refused. `changePassword` and reset both set `passwordChangedAt` to now.
- A blocked user has `active = false`, and the filter treats the token as no token (401).
- Cost: one small database read per request. I chose that so a lost phone can be logged out at once.

Open: `B/config/JwtTokenFilter.java` (`madeBeforePasswordChange`), `B/services/AuthService.java`
(`changePassword`).

## 4. Two people tap "I'm going to help" at the same moment. What happens?

- `RescueCase` has a `@Version` number (optimistic locking). Both requests read version 5.
- The first save writes version 6. The second save says "update ... where version = 5", finds no such row,
  and Hibernate throws an error.
- `GlobalExceptionHandler.handleSameTime` turns it into 409 "Someone else just changed this SOS. Please refresh."
- If the second request arrives after the first has finished, `CaseService.help` sees status GOING and
  answers 409 "Priya is already going to help. Thank you!".

Open: `B/models/RescueCase.java` (`@Version`), `B/services/CaseService.java` (`help`),
`B/config/GlobalExceptionHandler.java` (`handleSameTime`).

## 5. Explain the Haversine formula and why you use a box first

- Haversine gives the distance between two points on a ball (the Earth, radius 6371 km) from their
  latitude and longitude. `GeoUtil.distanceKm` is that formula.
- Running it for every SOS in the table would be slow. So `GeoUtil.box` first makes a square around the user
  (lat and lng, plus and minus the radius), and MySQL returns only the rows inside it, using the
  `(latitude, longitude)` index.
- Java then works out the exact distance for those few rows, drops the ones in the corners of the square
  that are too far, and sorts: emergencies first, then nearest.

Open: `B/services/GeoUtil.java` (`distanceKm`, `box`), `B/services/CaseService.java` (`loadNear`),
`B/models/RescueCase.java` (the `@Index` lines).

## 6. How does the email OTP work?

- `OtpService.sendCode` makes a 6-digit code with `SecureRandom` (not `Random`, which can be guessed),
  saves it in `otp_codes` with an expiry time, and emails it.
- Rules: valid for 10 minutes, a new code only after 60 seconds, at most 5 wrong tries, and a code works once.
- On the online demo the host blocks email, so the sign-up code is shown on screen (`devCode`). A password
  reset code is never shown, so reset is off there.

Open: `B/services/OtpService.java` (`sendCode`, `sentRecently`), `B/models/OtpCode.java`,
`B/services/AuthService.java` (`stopResetOnDemo`).

## 7. What is a token bucket? What limits did you set? What about a proxy?

- Each IP address gets a bucket of tokens for each kind of request. A request takes one token. Tokens come
  back over time. An empty bucket means 429 with a `Retry-After` header that says how many seconds to wait.
- Limits: login 10 a minute; each sign-up, code and password step 5 per 10 minutes; new SOS 5 per
  10 minutes; everything else 120 a minute. Buckets not used for 15 minutes are forgotten.
- Behind Render's proxy every request seems to come from the proxy, so `clientIp` reads the first address
  in `X-Forwarded-For`. Honest limit: without a trusted proxy in front, a client could fake that header.

Open: `B/config/RateLimitFilter.java` (`doFilterInternal`, `group`, `newBucket`, `clientIp`).

## 8. What does @Transactional do in help()? Why readOnly on lists? What is the N+1 problem?

- `@Transactional` makes the method one unit: the status change, the timeline line and the notification
  are all saved, or none of them if something fails in the middle.
- `readOnly = true` on list methods tells Hibernate it does not need to track changes, which is lighter.
- N+1: loading 20 SOS and then 1 more query per SOS for its reporter is 21 queries. `@EntityGraph` on the
  repository method loads the reporter, helper and clinic in the same SQL, so it stays 1 query.

Open: `B/services/CaseService.java` (`help`, the list methods), `B/repositories/RescueCaseRepository.java`
(`@EntityGraph`).

## 9. How is a form validated on both sides, and how do errors become one format?

- Browser: React Hook Form with the rules in `rules.js`, so the message shows under the field at once.
- Server: the same rules as annotations on Java records in `Forms.java` (`@NotBlank`, `@Pattern`, `@Size`),
  switched on by `@Valid` in the controller. So wrong data is refused even from Postman.
- One `@RestControllerAdvice` catches every error and builds a `ProblemDetail` (RFC 9457) with `title`,
  `status`, `detail` and `message`. No stack trace ever goes to the client.
- `firstInFormOrder`: when several fields are wrong, it walks the record's fields in order and returns the
  first error, so the server names the same field that React shows first.

Open: `F/rules.js`, `B/dto/Forms.java`, `B/config/GlobalExceptionHandler.java` (`problem`,
`firstInFormOrder`).

## 10. React: protected routes, Context, lazy loading, and what happens while the server wakes

- `AuthContext` holds who is logged in, so any component can call `useAuth()` without passing props down.
- `Protected` wraps a page: no user means go to `/login` (or `/welcome` on a first visit); a user on an
  admin page goes home with a message.
- `page()` in `App.jsx` wraps each page in `lazy`, so it is a separate small file. `Suspense` shows a
  loader while it downloads. Only Welcome, Login and Home are in the first download.
- The free server sleeps. `callApi` retries reads for up to 3 minutes. For a guest's public lists,
  `readFast` shows the copy saved in the browser at once and loads the page again when the real answer comes.

Open: `F/auth.jsx`, `F/components/Protected.jsx`, `F/App.jsx` (`page`, `Suspense`), `F/api.js` (`readFast`).

---

## Two more that may come up

**Why are photos stored in MySQL, and how do you know a file is really a photo?**
One database holds everything, so a backup is one file and there is no separate file server to pay for.
The type is read from the first bytes of the file (JPEG starts with `FF D8 FF`, PNG with `89 P N G`),
not from its name, so a renamed file is refused. Open: `B/services/PhotoService.java` (`save`).

**What is the difference between fixedDelay and cron in @Scheduled?**
`fixedDelay` waits a set time after the last run ends (the SOS timeout job: every 5 minutes).
`cron` runs at a clock time (the demo data reset: every night at 3:30 am).
Open: `B/services/CaseTimeoutJob.java`, `B/DemoData.java`.

**How are the MySQL tables created and changed? What does Flyway do?**
On real MySQL the tables are made by Flyway, not by Hibernate: the numbered SQL files in
`src/main/resources/db/migration` (`V1__baseline.sql`, then `V2__...`). On every start Flyway runs the
files it has not run yet and records them in a `flyway_schema_history` table, so the schema moves forward
one version at a time and the same change never runs twice. `baseline-on-migrate=true` lets Flyway adopt a
database that already had tables from an older version (it marks it at `baseline-version=1` and then applies
V2 onward). Hibernate is set to `ddl-auto=validate`, so it only checks that the entities match the tables
Flyway built and never alters the schema itself. The H2 demo is the opposite: Flyway is off and
`ddl-auto=create` builds throwaway tables each start, because that database is wiped on every restart anyway.
Open: `jeevsetu-backend/src/main/resources/db/migration/`, `application.properties` (the `spring.flyway.*`
and `ddl-auto` lines), `application-demo.properties`.

---

## Free hosting, in one breath

The API is on Render's free plan: 512 MB memory, sleeps after 15 minutes idle, 1 to 2 minutes to wake.
The demo database is H2 in memory, so data resets on restart and every night. The React site is on
GitHub Pages. A real launch needs a persistent MySQL (its schema is already managed by Flyway) and an
always-on server. A host/uptime monitor can watch `/actuator/health`, and every reply carries an
`X-Request-Id` header so one request can be followed through the logs.
