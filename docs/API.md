# JeevSetu API contract (v1, final)

The front end and the back end both follow this file exactly. If something here is wrong, change this file first, then the code.

- Base URL: `http://localhost:8086` (dev). Every path starts with `/api`.
- JSON in and out (`Content-Type: application/json`), except the two multipart endpoints and `GET /api/photos/{id}`.
- Auth: `Authorization: Bearer <jwt>`. The token lasts 7 days. A blocked user's token is treated as no token (401).
- Auth column: **public** = no token needed; **USER** = any logged-in user (USER or ADMIN); **ADMIN** = admin only.
- Dates: `LocalDateTime` as an ISO string without zone, e.g. `"2026-12-14T10:30:00"`. Server time is India time (Asia/Kolkata).
- Numbers: ids are `long`; `latitude`, `longitude`, `distanceKm` are `double` (`distanceKm` rounded to 1 decimal, `null` when the caller sent no lat/lng).
- Text inputs are trimmed by the backend before checking. Email is lower-cased.

## 1. Errors

Every error is an RFC 9457 problem detail (`Content-Type: application/problem+json`):

```json
{ "title": "Conflict", "status": 409, "detail": "Plain English sentence for the user.", "message": "Plain English sentence for the user." }
```

`message` is the same text as `detail` (React reads `message`). `type` is left out (= `about:blank`).
The only extra fields ever added: `code` and `email` (NOT_VERIFIED login) and `devCode` (demo mode, see 2.9).

Rate limit (per IP, Bucket4j): login 10/min; each of register, verify-email, resend-code, forgot-password,
reset-password 5 per 10 min; `POST /api/cases` 5 per 10 min; everything else 120/min. Over the limit:
429 `"Too many requests. Please wait N seconds and try again."` with a `Retry-After: N` header (exposed to CORS).

| Status | When |
|---|---|
| 400 | Validation failed (first field message is returned), bad enum value, missing param, wrong type, bad photo type |
| 401 | No token / bad or expired token / blocked user. Message: `"Please log in again."` |
| 403 | Logged in but not allowed (wrong role, not your case). Login of an unverified user (see 2.4) |
| 404 | Id not found. Message like `"SOS not found."` / `"Clinic not found."`. An unknown route gives 404 `"Not found."` only with a valid token; without one it gives 401 (secure by default, so a stranger can't find out which routes exist) |
| 409 | Action not allowed in the current state (e.g. `"Amit is already going to help. Thank you!"`) or duplicate (email taken, already flagged) |
| 413 | Photo bigger than 5 MB: `"Photo must be 5 MB or smaller."` |
| 429 | Resend code within 60 s: `"Please wait a minute before asking for a new code."`; 5 wrong passwords: `"Too many tries. Try again in 10 minutes."` (never for sample accounts on the public demo); rate limit (above) |
| 503 | Demo data still loading: `"JeevSetu is starting up, please try again in a few seconds."` |
| 500 | Anything else: `"Something went wrong. Please try again."` (never a stack trace) |

## 2. Shared JSON shapes

### 2.1 UserDto (only ever sent to the user themself or to the admin)
```json
{
  "id": 2, "name": "Amit Shah", "email": "amit@gmail.com", "phone": "9000000002",
  "city": "Thane", "address": "Naupada, Thane West",
  "role": "USER",                      // "USER" | "ADMIN"
  "latitude": 19.1860, "longitude": 72.9750, "locationName": "Thane station",  // may be null
  "active": true, "createdAt": "2026-12-01T09:00:00"
}
```
Never sent: password, verified flag internals, demoAccount.

### 2.2 PersonDto (the only user data shown on public screens)
```json
{ "id": 2, "name": "Amit Shah" }
```
No email, phone or address of the reporter or helper is ever public.

### 2.3 CaseDto
```json
{
  "id": 42,
  "code": "JS-1042",                  // "JS-" + (1000 + id)
  "animal": "DOG",                    // DOG|CAT|COW|GOAT|BIRD|MONKEY|HORSE|OTHER
  "animalOther": null,                // typed name when animal = OTHER (e.g. "Snake"), else null
  "animalName": "Dog",                // label, or animalOther for OTHER
  "problem": "BLEEDING",              // BLEEDING|ACCIDENT|UNCONSCIOUS|CANT_WALK|TRAPPED|SICK|SKIN|WEAK
  "title": "Dog · Bleeding",          // animalName + " · " + problem label
  "urgency": "EMERGENCY",             // EMERGENCY|HELP
  "status": "OPEN",                   // OPEN|GOING|AT_VET|SAFE|CLOSED
  "wild": false,                      // true for MONKEY and for OTHER names in the wild list (snake, peacock...): UI shows "keep distance"
  "note": "Near the bus stop, limping",   // may be null
  "address": "Station Road, Thane West",  // may be null
  "landmark": "Opposite platform 1",      // may be null
  "city": "Thane",
  "latitude": 19.1863, "longitude": 72.9762,
  "photoUrl": "/api/photos/7",        // null when no photo
  "reporter": { "id": 2, "name": "Amit Shah" },
  "helper": null,                     // PersonDto or null
  "reached": false,
  "clinic": null,                     // { "id": 3, "name": "..." } or null
  "clinicOther": null,                // typed clinic name when not in the list
  "closeReason": null,                // ALREADY_HELPED|ANIMAL_GONE|WRONG_REPORT|OTHER, only when CLOSED; EXPIRED = closed by the server after 7 days with no update
  "safeNote": null,                   // optional text written when marked safe
  "removed": false,                   // admin soft-hide
  "removedReason": null,
  "flagCount": 0,                     // real count for ADMIN, always 0 for others
  "flaggedByMe": false,               // false when no token
  "reviewed": false,                  // admin pressed "Keep, it's real"
  "demo": true,                       // seeded demo case: UI shows a small "Demo" tag
  "distanceKm": 1.2,
  "createdAt": "...", "updatedAt": "...",
  "goingAt": null, "reachedAt": null, "atVetAt": null, "safeAt": null, "closedAt": null,
  "contact": null,                    // { "role": "helper"|"reporter", "name": "Amit Shah", "phone": "9000000002" }: only for the reporter (gets the helper) and the helper (gets the reporter), only while GOING or AT_VET
  "releaseAt": null                   // when the server will auto-free this SOS if the helper goes quiet (null unless GOING/AT_VET). Before reaching: 60 min from "I'm going", +60 per helper update, never past 2 h. After "reached": 3 h, never past 6 h
}
```

### 2.4 UpdateDto (timeline row)
```json
{
  "id": 9, "user": { "id": 3, "name": "Priya Patil" },
  "text": "Reached. It is near the tea stall.",
  "photoUrl": "/api/photos/12",       // or null
  "type": "UPDATE",                    // UPDATE (person wrote it) | STATUS (system line, e.g. "Amit is going to help")
  "createdAt": "...",
  "canDelete": true                    // true only for the author of this update or an ADMIN; the UI shows a delete action on those rows (DELETE /api/cases/{id}/updates/{updateId})
}
```

### 2.5 ClinicDto
```json
{
  "id": 3, "name": "Thane Animal Care Clinic", "type": "PRIVATE",  // GOVT|PRIVATE|NGO|GAUSHALA
  "area": "Naupada", "address": "Gokhale Road, Naupada", "city": "Thane",
  "phone": "9000000101", "latitude": 19.19, "longitude": 72.97,
  "open24h": true, "demo": true, "distanceKm": 0.8
}
```
UI rule: when `demo` is true or the phone contains `X`, show "Demo clinic" and no Call button.

### 2.6 HelplineDto
```json
{ "id": 1, "name": "Emergency (police, fire, ambulance)", "kind": "EMERGENCY",
  "city": "All India", "phone": "112", "demo": false }
```
`kind`: EMERGENCY|FIRE|FOREST|ANIMAL_HELPLINE|NGO. The Helplines screen always shows "Public numbers, verify before calling." Demo rows show "Demo number" and no Call button.

### 2.7 NotificationDto
```json
{ "id": 5, "message": "Priya is going to help your Dog · Bleeding SOS.", "link": "/case/42", "seen": false, "createdAt": "...",
  "caseStatus": "GOING" }   // status of the linked case at read time (OPEN|GOING|AT_VET|SAFE|CLOSED), or null if the notification is not about a case; lets the list grey out ones already resolved
```

### 2.8 AuthResponse
```json
{ "token": "eyJ...", "user": { ...UserDto } }
```

### 2.9 Demo mode code
When `app.demo.show-code=true` (Render free blocks SMTP), every response that "sent a code" also contains `"devCode": "123456"` and the frontend shows it on screen under the code box ("Demo mode: your code is 123456"). With real mail, `devCode` is absent.

## 3. Health

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/ping` | public | 200 `{ "message": "JeevSetu API is running", "ready": true }` (`ready` false while demo data loads) |
| GET | `/actuator/health` | public | 200 `{ "status": "UP" }` when the app and database answer, else 503 `{ "status": "DOWN" }`. No details are exposed; every other Actuator endpoint is closed. For a host/uptime monitor |

`/api/ping` is never blocked by the 503 "starting up" filter. While demo data loads, every other `/api/**` returns 503.

**Every response carries an `X-Request-Id` header** (an 8-character id, also written on each server log line via MDC), so one request can be traced through the logs.

## 4. Auth (`/api/auth`, all public)

| Method | Path | Body | 200 response | Errors |
|---|---|---|---|---|
| POST | `/api/auth/register` | `{ "name", "email", "phone", "city", "password" }` | `{ "message": "We sent a 6-digit code to amit@gmail.com.", "email": "amit@gmail.com", "devCode"? }` | 400; 409 `"An account with this email already exists. Please log in."` (only for a VERIFIED user; an unverified one is overwritten) |
| POST | `/api/auth/verify-email` | `{ "email", "code" }` | AuthResponse (also sends welcome email + notification) | 400 `"Wrong or expired code."`; 400 after 5 tries `"Too many tries. Ask for a new code."` |
| POST | `/api/auth/resend-code` | `{ "email", "purpose" }` purpose = `VERIFY_EMAIL`\|`RESET_PASSWORD` | `{ "message": "We sent a new code.", "devCode"? }` | 429; unknown email still returns 200 (does not reveal accounts) |
| POST | `/api/auth/login` | `{ "email", "password" }` | AuthResponse | 401 `"Wrong email or password."` (same text for unknown email and wrong password); 403 `{ "message": "Please verify your email first. We sent you a new code.", "code": "NOT_VERIFIED", "email": "...", "devCode"? }`; 403 `"Your account is blocked. Please contact the admin."` |
| POST | `/api/auth/forgot-password` | `{ "email" }` | `{ "message": "If this email has an account, we sent a code to it." }` (same message whether or not the email exists; never a `devCode`) | 400; public demo: 403 `"The free demo can't send emails, so password reset is off here. Make a new account or use Try as User."` (also for resend-code with RESET_PASSWORD and reset-password) |
| POST | `/api/auth/reset-password` | `{ "email", "code", "newPassword" }` | `{ "message": "Password changed. Please log in." }` | 400 wrong/expired code |

## 5. Me (USER)

| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/api/me` | - | UserDto |
| PUT | `/api/me` | `{ "name", "phone", "city", "address" }` (address optional) | UserDto |
| PUT | `/api/me/password` | `{ "oldPassword", "newPassword" }` | `{ "message": "Password changed." }`; 400 `"Old password is wrong."`; 400 if new = old |
| PUT | `/api/me/location` | `{ "latitude", "longitude", "locationName" }` (locationName optional, max 80) | UserDto. Saved so "people near" counts work. Frontend calls it when the user picks GPS or a place in the location sheet |

## 6. Cases

### 6.1 Reading

| Method | Path | Auth | Query | Response |
|---|---|---|---|---|
| GET | `/api/cases` | public | `lat`, `lng` (optional, together), `status` = `ACTIVE` (default: OPEN+GOING+AT_VET) \| `ALL` \| `OPEN` \| `GOING` \| `AT_VET` \| `SAFE` \| `CLOSED`, `radiusKm` (optional, 1-500, needs lat/lng), `animal` (optional enum), `page` (from 0), `size` (rows per page, default 50, max 100) | `CaseDto[]`. Removed cases are never in this list. With lat/lng: sorted EMERGENCY first, then nearest. Without: newest first |
| GET | `/api/cases/counts` | public | `lat`, `lng`, `radiusKm` (all optional) | `{ "open": 5, "going": 3, "atVet": 2, "safe": 6, "closed": 3 }` within the radius (for the Nearby segment counts and the Home tab badge) |
| GET | `/api/cases/my` | USER | - | `CaseDto[]` I reported, newest `updatedAt` first, removed ones included |
| GET | `/api/cases/helping` | USER | - | `CaseDto[]` where I am the helper, newest `updatedAt` first |
| GET | `/api/cases/{id}` | public | `lat`, `lng` optional | `{ "case": CaseDto, "updates": UpdateDto[] (oldest first), "nearClinics": ClinicDto[] (3 nearest to the case, distanceKm from the case) }`. A removed case returns 404 except to its reporter and to ADMIN |
| GET | `/api/stats` | public | - | `{ "needHelp": 11, "beingHelped": 9, "safe": 5, "closed": 3, "total": 28, "users": 10 }` (removed cases not counted) |

`/api/cases/my`, `/api/cases/helping` and `/api/cases/counts` must be matched before `/api/cases/{id}`.

### 6.2 Creating (USER, multipart/form-data)

`POST /api/cases`

| Field | Type | Rule |
|---|---|---|
| `animal` | text | required, enum above |
| `animalOther` | text | required when animal = OTHER, 2-40 letters/spaces; ignored otherwise |
| `problem` | text | required, enum above |
| `urgency` | text | required, EMERGENCY \| HELP |
| `note` | text | optional, max 300 |
| `address` | text | optional, max 200 |
| `landmark` | text | optional, max 80 |
| `city` | text | optional, max 40 (frontend sends the city from reverse geocoding or the user's profile city; backend falls back to the reporter's city) |
| `latitude` | number | required, -90..90 |
| `longitude` | number | required, -180..180 |
| `photo` | file | **optional**; JPG/PNG/WEBP, max 5 MB (frontend shrinks to 1000 px JPEG). Wrong type: 400 `"Photo must be a JPG, PNG or WEBP image."` |

Response 201:
```json
{ "case": CaseDto, "alerted": 4, "similarId": 41 }
```
`alerted` = number of other active users whose saved location is within 10 km (Haversine). Each of them gets a notification "New SOS near you: Dog · Bleeding (1.2 km)". Admins get one too. A STATUS update "SOS sent" is added.

`similarId` = the id of an active SOS for the same animal type within 100 m, reported in the last hour, or `null`. The SOS is still created either way (two people may see two animals); the frontend only uses it to ask "Someone just reported this animal — open that SOS instead?" to avoid duplicates.

Limit: a user may have at most 5 OPEN cases at once, else 409 `"You already have 5 open SOS. Close one first."`.

### 6.3 Actions (all USER, all return the updated CaseDto unless noted)

The case must not be removed (409 `"This SOS was removed by the admin."`). Each action adds a STATUS update and notifies the other side (reporter or helper).

| Method | Path | Who | Allowed when | Effect | Body |
|---|---|---|---|---|---|
| PUT | `/api/cases/{id}/help` | anyone except the reporter | status OPEN, no helper | helper = me, status GOING, goingAt = now. 409 `"Someone is already going to help."`; 403 `"You reported this SOS, so you can't be the helper."` | - |
| PUT | `/api/cases/{id}/reached` | the helper | GOING and reached = false | reached = true, reachedAt = now | - |
| PUT | `/api/cases/{id}/release` | the helper | GOING | helper = null, reached = false, status OPEN ("I can't go anymore") | - |
| PUT | `/api/cases/{id}/at-vet` | the helper | GOING and reached = true | status AT_VET, atVetAt = now, clinic or clinicOther saved | `{ "clinicId": 3 }` or `{ "clinicOther": "Ambernath gaushala" }` (exactly one; clinicOther 2-100) |
| PUT | `/api/cases/{id}/safe` | the reporter, the helper or ADMIN | GOING or AT_VET | status SAFE, safeAt = now, safeNote saved | `{ "note": "Wound cleaned, back on its street." }` (optional, max 300) |
| PUT | `/api/cases/{id}/close` | the reporter or ADMIN | OPEN | status CLOSED, closedAt = now | `{ "reason": "ANIMAL_GONE" }` (ALREADY_HELPED\|ANIMAL_GONE\|WRONG_REPORT\|OTHER) |
| POST | `/api/cases/{id}/updates` | any USER | OPEN, GOING or AT_VET | adds an UPDATE row, case.updatedAt = now. Multipart: `text` (required, 2-500), `photo` (optional, same rules as 6.2). Returns **UpdateDto** (201) | multipart |
| DELETE | `/api/cases/{id}/updates/{updateId}` | the author of the update or ADMIN | any status | deletes that timeline row (only `type` UPDATE; its photo goes too). If the admin deletes someone else's, the writer is notified. Returns 200 `{ "message": "Update deleted." }`. 404 `"Update not found."`; 409 `"This line is part of the SOS history and can't be deleted."` for a STATUS line; 403 `"Only the person who wrote this update or the admin can delete it."` | — |
| POST | `/api/cases/{id}/flag` | anyone except the reporter and ADMIN | any status | one CaseFlag per user, flagCount + 1, admins notified. Returns `{ "message": "Thanks. The admin will check this SOS.", "flagCount": 0 }` (flagCount 0 for non-admin as in 2.3). 409 `"You already reported this SOS."`; 409 `"The admin already checked this SOS."` when reviewed = true; 403 for own case | `{ "reason": "Looks fake" }` (optional, max 200) |

Wrong person: 403 `"Only the helper can do this."` / `"Only the reporter can do this."`. Wrong state: 409 with a plain reason, e.g. `"This SOS is already safe."`.

## 7. Photos

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/photos/{id}` | public | Image bytes, `Content-Type` as stored, `Cache-Control: max-age=2592000, public`. `?size=thumb` returns a small JPEG copy (short side 160 px) with a 1-year cache + `ETag` for lists. 404 if missing |

Photos are uploaded only through `POST /api/cases` and `POST /api/cases/{id}/updates`. Stored in the `photos` table (LONGBLOB). JSON never contains photo bytes, only `photoUrl`.

## 8. Clinics and helplines

| Method | Path | Auth | Query / body | Response |
|---|---|---|---|---|
| GET | `/api/clinics` | public | `lat`, `lng` optional, `type` optional | `ClinicDto[]`, nearest first (by name without lat/lng) |
| GET | `/api/clinics/{id}` | public | `lat`, `lng` optional | ClinicDto |
| GET | `/api/helplines` | public | `city` optional (also returns "All India" rows) | `HelplineDto[]` |

## 9. Notifications (USER)

| Method | Path | Response |
|---|---|---|
| GET | `/api/notifications` | `NotificationDto[]` newest first, max 50 |
| GET | `/api/notifications/count` | `{ "count": 3 }` unseen |
| PUT | `/api/notifications/seen` | `{ "message": "ok" }` marks all seen |

Frontend polls `/count` every 30 s while the tab is visible (no push service).

## 10. Admin (`/api/admin/**`, ADMIN only; others get 403)

Public demo only (`app.demo.show-code=true`): for accounts that are not sample accounts the users list hides details (name `"Rahul S."`, email `"r•••@gmail.com"`, phone `"98•••••210"`, address / locationName `"Hidden on the demo"`, latitude / longitude null) and search matches the name only. Blocking a sample account and editing / deleting a sample clinic or helpline give 403 `"Not allowed on the public demo, so the next visitor sees the same data."`. The sample data is put back every night at 3:30 am.

| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/api/admin/stats` | - | `{ "needHelp", "beingHelped", "safe", "closed", "removed", "flagged", "users", "blockedUsers" }` (all int; `flagged` = not removed, flagCount > 0, reviewed = false) |
| GET | `/api/admin/cases` | query `status` (as 6.1, default ALL), `removed` (`true`\|`false`\|omit = both) | `CaseDto[]` newest first, with real flagCount |
| GET | `/api/admin/cases/flagged` | - | `CaseDto[]` flagged (as above), most flags first |
| GET | `/api/admin/cases/{id}/flags` | - | `[{ "user": PersonDto, "reason": "Looks fake", "createdAt": "..." }]` |
| PUT | `/api/admin/cases/{id}/keep` | - | CaseDto. Deletes its flags, flagCount = 0, reviewed = true ("Keep, it's real") |
| PUT | `/api/admin/cases/{id}/remove` | `{ "reason": "Fake report" }` (required, 3-200) | CaseDto. removed = true, reporter notified. Soft hide: nothing is deleted |
| PUT | `/api/admin/cases/{id}/restore` | - | CaseDto. removed = false |
| GET | `/api/admin/users` | query `q` optional (name or email contains) | `UserDto[]` with extra `"reports": int, "helped": int` |
| PUT | `/api/admin/users/{id}/toggle-active` | - | UserDto. 409 `"You can't block yourself."` |
| POST | `/api/admin/clinics` | ClinicForm | ClinicDto (201) |
| PUT | `/api/admin/clinics/{id}` | ClinicForm | ClinicDto |
| DELETE | `/api/admin/clinics/{id}` | - | `{ "message": "Clinic deleted." }`. Cases that pointed to it keep the name in `clinicOther` |
| POST | `/api/admin/helplines` | HelplineForm | HelplineDto (201) |
| PUT | `/api/admin/helplines/{id}` | HelplineForm | HelplineDto |
| DELETE | `/api/admin/helplines/{id}` | - | `{ "message": "Helpline deleted." }` |

ClinicForm: `{ "name", "type", "area", "address", "city", "phone", "latitude", "longitude", "open24h" }`
HelplineForm: `{ "name", "kind", "city", "phone" }`

## 11. Validation messages (backend `dto/Forms.java` and frontend `src/rules.js` use the same rules and the same words)

| Field | Rule | Message |
|---|---|---|
| name | `^[A-Za-z][A-Za-z .]{1,39}$` | "Name must be 2-40 letters." |
| email | valid email, max 60 | "Enter a valid email." |
| phone | `^[6-9][0-9]{9}$` | "Enter a 10-digit mobile number." |
| city | `^[A-Za-z][A-Za-z .]{1,39}$` | "City must be 2-40 letters." |
| address (profile) | optional, max 200 | "Address can be up to 200 characters." |
| password / newPassword | `^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,20}$` | "Password must be 8-20 characters with upper case, lower case, a number and a symbol." |
| oldPassword | required | "Enter your old password." |
| code | `^\d{6}$` | "Enter the 6-digit code." |
| animalOther | `^[A-Za-z][A-Za-z ]{1,39}$` when OTHER | "Animal name must be 2-40 letters." |
| note / safe note | max 300 | "Note can be up to 300 characters." |
| case address | max 200 | "Address can be up to 200 characters." |
| landmark | max 80 | "Landmark can be up to 80 characters." |
| latitude / longitude | required, ranges | "Pick the place on the map." |
| update text | 2-500 | "Write 2-500 characters." |
| clinicOther | 2-100 | "Clinic name must be 2-100 characters." |
| flag reason | optional, max 200 | "Reason can be up to 200 characters." |
| remove reason | 3-200 | "Write a reason (3-200 characters)." |
| clinic name | 3-80 | "Clinic name must be 3-80 characters." |
| clinic area | 2-40 | "Area must be 2-40 characters." |
| clinic/helpline phone | `^[0-9+\- ]{3,16}$` | "Enter a valid phone number." |
| helpline name | 3-60 | "Name must be 3-60 characters." |
| enums | exact value | "Choose a valid option." |

## Changes by backend (14 Dec 2026)

The backend follows every endpoint above. These are the small points the contract left open and how the backend fills them, so the frontend can match:

1. **Order of checks in every case action**: removed? (409) → right state? (409) → right person? (403). So "reached before anyone pressed help" is 409 `"Nobody is going to help yet."`, and a reporter pressing help on their own OPEN SOS is 403.
2. **Extra 409 / 403 messages**:
   - `/reached` twice: 409 `"You already marked that you reached."`
   - `/at-vet` before reached: 409 `"Tap \"I've reached\" first."`
   - `/safe` on OPEN: 409 `"Nobody is helping yet. Close the SOS if it is not needed."`; wrong person: 403 `"Only the reporter or the helper can do this."`
   - `/close` on GOING / AT_VET: 409 `"Someone is helping, so this SOS can't be closed. Mark it safe instead."`
   - State texts: OPEN `"Nobody is going to help yet."`, GOING `"Someone is already going to help."`, AT_VET `"This SOS is already at the vet."`, SAFE `"This SOS is already safe."`, CLOSED `"This SOS is closed."`
   - `/flag` by ADMIN: 403 `"The admin checks reports and can't send one."`; own case: 403 `"You reported this SOS, so you can't report it as fake."`
   - Admin `/remove` on a removed SOS, `/restore` on one that isn't removed: 409.
   - USER token on `/api/admin/**`: 403 `"Only the admin can do this."`
3. **Query params**: `lat` without `lng` (or the other way round) gives 400 `"Send both lat and lng."`. `radiusKm` outside 1-500 gives 400 `"Radius must be 1-500 km."`. `radiusKm` with no lat/lng is **ignored** (no error). A bad `status`, `animal` or `type` gives 400 `"Choose a valid option."`.
4. **Validation**: email rule = `^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$`, max 60. Passwords are **not** trimmed. When several fields are wrong, the message is for the **first field in form order** (the order of the body in this file). Extra messages: clinic address `"Address must be 5-200 characters."`, locationName `"Place name can be up to 80 characters."`, case `city` `"City must be 2-40 letters."` (max 40 only), new password = old `"New password must be different from the old one."`. Unreadable JSON gives 400 `"Please check the form."`, a wrong path type (`/api/cases/abc`) or a missing part gives 400 `"Please check the request."`, and an unknown route gives 404 `"Not found."` (401 `"Please log in again."` when there is no valid token).
5. **Photos**: the type is checked from the **file's first bytes** (JPEG/PNG/WEBP), not from its name, and is stored that way. A renamed .gif is still 400.
6. **Email**: if Gmail fails to send a code, the answer is 500 `"Could not send the email. Please try again in a minute."`. Demo accounts (`demoAccount=true`) never get emails, and their codes are only printed in the server console (or returned as `devCode` in demo mode). Login of an unverified user within 60 s of the last code does not send a new one; in demo mode `devCode` is the latest code that still works.
7. **resend-code** with `VERIFY_EMAIL` for an already verified account: 200 `"We sent a new code."` and nothing is sent. **reset-password** also marks an unverified account as verified (the code proved the email).
8. **Labels used in `title`** (from my first design mock-up): BLEEDING "Bleeding", ACCIDENT "Hit by vehicle", UNCONSCIOUS "Not moving", CANT_WALK "Can't walk", TRAPPED "Stuck / trapped", SICK "Sick / vomiting", SKIN "Ticks / skin", WEAK "Weak / hungry". Example: `"Dog · Hit by vehicle"`.
9. **wild**: MONKEY, or an OTHER name with a whole word from: snake, cobra, python, viper, peacock, peahen, owl, deer, fox, jackal, leopard, tiger, bear, wolf, hyena, crocodile, boar, elephant, eagle, vulture, hawk, porcupine, mongoose, lizard, civet, langur (a plural with "s" counts too).
10. **Lists**: `/api/cases/helping` leaves out removed SOS. Admin users `reports` = every SOS they sent (removed ones too), `helped` = SOS where they are the helper now (`/release` clears the helper). `/api/helplines` puts "All India" first, then the city's numbers.
11. **Times** are whole seconds (`"2026-12-14T10:30:00"`), India time.
12. **Notification texts**: "<First> is going to help your <title> SOS.", "<First> reached your <title> SOS.", "<First> can't go to your <title> SOS anymore. It is open again.", "<First> took your <title> SOS to <clinic>.", "<First> marked your <title> SOS safe.", "The <title> SOS you helped is marked safe. Thank you!", "<First> posted an update on the <title> SOS.", "New SOS near you: <title> (1.2 km)", admins far away get "New SOS: <title> in <city>", "An SOS was reported as fake: <title> (JS-1009).", "Your <title> SOS was removed by the admin: <reason>", "Your <title> SOS is visible again.", "The admin closed your <title> SOS.", and on verify "Welcome to JeevSetu! Set your location to get SOS alerts near you." (link `/profile`). Every link is `/case/<id>` unless noted.
13. **Timeline STATUS lines**: "SOS sent", "<First> is going to help", "<First> reached the spot", "<First> can't go anymore. The SOS is open again", "Taken to <clinic>", "Marked safe by <First>", "SOS closed: <reason label>" (ALREADY_HELPED "Someone already helped", ANIMAL_GONE "The animal is not there now", WRONG_REPORT "Reported by mistake", OTHER "Other reason").

## Changes after the code review (14 Dec 2026, evening)

1. **Own SOS left out of nearby lists**: for a logged-in USER, `GET /api/cases` and `GET /api/cases/counts` skip the SOS that user reported (they are on Home and in `/api/cases/my`). Guests and the admin see every SOS. So Home, the Nearby badge and the Nearby "Need help" segment show the same number.
2. **Two changes at the same moment**: `RescueCase` has a `@Version` number. If two people change the same SOS at once (for example both tap "I'm going"), the second one gets 409 `"Someone else just changed this SOS. Please refresh."` (also when MySQL stops one of the two saves).
3. **Register**: checks first, saves after. A code sent less than 60 s ago gives 429 `"Please wait a minute before asking for a new code."`; an unverified account whose code is still valid gives 409 `"A code was already sent to this email. Enter it or wait 10 minutes."` (nothing is overwritten). The React app then opens the code screen.
4. **Login**: 5 wrong passwords in a row lock the account for 10 minutes: 429 `"Too many tries. Try again in 10 minutes."` (also with the right password while locked). A right password resets the counter.
5. **Password change / reset**: every login token made before the change stops working (401). `PUT /api/me/password` now also returns `token` and `user`, and the app keeps the new token.
6. **Demo mode only** (`app.demo.show-code=true`): forgot-password and resend-code (`RESET_PASSWORD`) for a sample account give 403 `"Password reset is turned off for sample accounts on the demo."`; `PUT /api/me/password` gives 403 `"Changing the password is turned off for sample accounts on the demo."`.
7. **Photos**: `GET /api/photos/{id}` gives 404 for a photo of a removed SOS, unless the viewer (Bearer token) is that SOS's reporter or the admin, and for a photo that belongs to no SOS (except for the admin). `Cache-Control: max-age=86400, private` (1 day, the browser only). The app loads such photos with the token.
8. **Admin**: remove and restore set `reviewed=true`, so the SOS never goes back to the "Reported as fake" list and cannot be flagged again. Stats are SQL counts.
9. **Logs**: no codes on the online demo (`app.otp.print-code=false`), no email addresses, no passwords.
10. **Settings**: `app.jwt.secret` has no default (from `JWT_SECRET` or `secret.properties`); `app.seed-demo-data` (default `true`, env `SEED_DEMO_DATA`) turns the sample data on or off.
