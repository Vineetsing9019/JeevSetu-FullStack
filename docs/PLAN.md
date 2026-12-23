# JeevSetu v1 plan

JeevSetu ("life bridge"): a traveller sees a hurt or sick animal, cannot stay, takes a photo and sends an SOS with the live location. People nearby see it sorted by urgency and distance, tap "I'm going", post updates, take it to a vet and mark it Safe. Free only: Leaflet + OpenStreetMap, browser GPS, Haversine in Java, Nominatim for address search, Gmail SMTP for codes.

The API contract is in [API.md](API.md). The front end and the back end both follow it exactly.

Stack: `jeevsetu-backend` Spring Boot 4.0.8, Java 17, MySQL `jeevsetu_db`, port 8086. `jeevsetu-frontend` React 19 + Vite + plain CSS + react-hook-form + react-router 7 + leaflet/react-leaflet, port 5176. Design = the approved preview `D:\jeevsetu-preview` (v0.2), with every vet/doctor piece dropped.

## 1. Decisions (final)

| Topic | Decision |
|---|---|
| Roles | USER and ADMIN only. No vet/doctor role |
| Status | OPEN → GOING → AT_VET → SAFE, plus CLOSED (reporter closes an OPEN SOS with a reason). "Removed" is an admin soft-hide flag, not a status. Old FAKE / HELP_ON_WAY / RESOLVED are gone |
| Urgency | EMERGENCY or HELP. The problem suggests one; the reporter can change it |
| Animals | DOG, CAT, COW, GOAT, BIRD, MONKEY, HORSE, OTHER (+ typed name) |
| Problems | BLEEDING, ACCIDENT, UNCONSCIOUS, CANT_WALK, TRAPPED, SICK, SKIN, WEAK |
| Photo | Optional (preview has Skip). With no photo, the UI shows the animal emoji tile. Report step 1 says "A photo helps people find it" |
| Case code | `JS-` + (1000 + id), shown on "SOS sent!" and the case page |
| Privacy | Public screens show reporter/helper **name only** (PersonDto). Never email, phone or home address |
| Wild animals | MONKEY and OTHER names like snake, peacock, owl, deer, fox, jackal, leopard → `wild: true` → the case page shows "Keep a distance. Call the forest department or a helpline" instead of handling tips |
| No medicine | No medicine names or doses anywhere. Every tip list ends with "Contact a vet as soon as you can." |
| Demo | Seeded rows have `demo=true`; the UI shows a small grey "Demo" tag on them and "Demo clinic" / "Demo number" on fake phones. Seed times are relative to start-up time so the app always looks fresh |
| Updates | Polling (Home every 30 s, notifications count every 30 s). No push service |
| Deploy | Same as Paw Friends: Render (Docker, demo profile with H2 MODE=MySQL, `app.demo.show-code=true`) + GitHub Pages frontend |

## 2. v1 features

From my first design mock-up:
1. Welcome, Login (demo buttons: "Vineet (admin)" and "Amit (user)"), Register, email OTP verify, forgot / reset password.
2. Home with location header + one big "Report an animal" SOS button, "My active SOS" track cards, "Need help near you" (top 5 OPEN, not mine, within radius).
3. Report in 4 steps: photo → animal → problem + urgency + note → place (map pin, live GPS, address search, landmark) → "SOS sent!".
4. Case page in the product-page look: hero photo, title, urgency tag, distance, time ago, order-style tracker, "Where" box with map + directions, note, folds for first aid / timeline / nearest clinics, ONE main button that changes with the state, extras in the ⋯ menu.
5. My SOS (I reported / I'm helping), Nearby list + map with radius, Profile with location + radius sheets, Clinics, Help.
6. Admin: stats, flagged ("Reported as fake") list, keep / remove / restore, all SOS incl. closed and removed, users block/unblock, clinics CRUD.

Added from research (all free, easy/medium):
7. Case code + live status tracker for the reporter (Animal Aid Unlimited / AnimApp).
8. "Within 2 / 5 / 10 / 25 / 50 km / any" filter and a count badge on the Nearby tab (`GET /api/cases/counts`).
9. "Alerted N people nearby" on SOS sent, from users' saved locations within 10 km, plus an in-app notification to each of them.
10. "Get directions" opens `https://www.google.com/maps/dir/?api=1&destination=<lat>,<lng>` (free link, no API key).
11. "Make it safe first" box on the case page and in the "I'm going" sheet: don't stop in traffic, move it off the road only if safe, use a cloth or blanket, keep distance from big or wild animals.
12. Quick check guide (Help → "What should I do?"): 3 yes/no questions (Is it bleeding? Can it move? Is it on a road or in danger?) → general tips + nearest 3 clinics + helplines. Pure frontend.
13. Helplines list (admin-managed table, "Public numbers, verify before calling", Call button only for real public numbers like 112 / 101).
14. Timeline with update photos from helpers.
15. Report as fake (one per user) + admin review.
16. Notifications page (bell on Home): someone is going, reached, at vet, safe, new SOS near you, your SOS removed.

Dropped as risky / out of scope: vets, chat, push notifications, WhatsApp API (only a share link), payments, medicine advice, live helper tracking.

## 3. Pages and screens (37)

Phone tab bar: USER = Home `/`, My SOS `/mine`, Nearby `/nearby`, Profile `/profile`; ADMIN = Home `/`, All SOS `/nearby`, Profile `/profile`. (The preview's 3 tabs + Nearby as the 4th for users, because the research says nearby helpers are the core; if it looks crowded, Nearby can sit on Home as "See all".) Each screen has one primary (filled) button at most.

Guest
| # | Route | Screen | Primary button |
|---|---|---|---|
| 1 | `/welcome` | Welcome (3 short slides, seen-flag in localStorage) | Get started |
| 2 | `/login` | Login + 2 demo buttons (outlined) + "Forgot password?" link | Log in |
| 3 | `/register` | Register: name, mobile, email, city, password | Create account |
| 4 | `/verify` | Email code (6 boxes, resend after 60 s, demo code shown in demo mode) | Verify |
| 5 | `/forgot` | Forgot password: email | Send code |
| 6 | `/reset` | Reset: code + new password + confirm | Change password |

User
| # | Route | Screen | Primary button |
|---|---|---|---|
| 7 | `/` | Home: location header, SOS hero, my active track cards, need help near you | Report an animal |
| 8 | `/report` step 1 | Photo: camera or gallery, Skip link | Next |
| 9 | `/report` step 2 | Animal: 8 tiles + Other name | Next |
| 10 | `/report` step 3 | Problem: 8 picks, urgency 2 picks, note | Next |
| 11 | `/report` step 4 | Place: PickMap, use live location, address search, landmark | Send SOS |
| 12 | `/sent/:id` | SOS sent!: code JS-1042, "alerted N people", photo, place | Track this SOS |
| 13 | `/case/:id` | Case details (product page) | changes with state (see 3.1) |
| 14 | sheet on 13 | "I'm going" safety sheet | Yes, I'm going |
| 15 | sheet on 13 | Add update (text + photo) | Post update |
| 16 | sheet on 13 | Took it to a vet (pick clinic or type name) | Save |
| 17 | sheet on 13 | It's safe now (optional note) | Mark safe |
| 18 | sheet on 13 | Close this SOS (reason) | Keep it open (Close is outlined) |
| 19 | sheet on 13 | Report as fake (reason) | Cancel (Report is outlined) |
| 20 | `/mine` | My SOS: tabs I reported / I'm helping with counts | none (list) |
| 21 | `/nearby` | SOS near you: segments Need help / Being helped / Safe, list | none |
| 22 | `/nearby?view=map` | Map view with coloured pins + radius circle | none |
| 23 | `/clinics` | Vet clinics nearest first, type filter | none |
| 24 | `/clinics/:id` | Clinic: map, type, 24x7, distance | Get directions |
| 25 | `/help` | Help & first aid: how it works, tips per problem, safety | What should I do? |
| 26 | `/help/check` | Quick check guide (3 questions → tips + clinics + helplines) | Next / Find help |
| 27 | `/helplines` | Helplines | none |
| 28 | `/notifications` | Notifications | none |
| 29 | `/profile` | Profile: avatar, rows (location, radius, edit, password, clinics, help, helplines, log out) | none |
| 30 | `/profile/edit` | Edit profile | Save |
| 31 | `/profile/password` | Change password | Change password |
| - | sheets | Location sheet (GPS or 16 demo places, saved with PUT /api/me/location) and Radius sheet | Use this place |

Admin
| # | Route | Screen | Primary button |
|---|---|---|---|
| 32 | `/` (admin) | Admin home: 4 stats, "Reported as fake" list | none |
| 33 | `/admin/flagged` | Flagged SOS (who flagged, why); on the case page the main button is "Keep, it's real", Remove is outlined | Keep, it's real |
| 34 | `/nearby` (admin) | All SOS: + Closed and Removed segments, Restore in ⋯ | none |
| 35 | `/admin/users` | Users with search, reports / helped counts, Block / Unblock (outlined) | none |
| 36 | `/admin/clinics` | Clinics list + Add / Edit sheet (place = map pin or my location) | Add a clinic |
| 37 | `/admin/helplines` | Helplines list + Add / Edit sheet | Add a helpline |
| - | `*` | Not found page | Go home |

### 3.1 Case page main button by state

| Viewer / state | Main button | Others (outlined / ⋯) |
|---|---|---|
| OPEN, not reporter | I'm going to help | Share (WhatsApp), Directions; ⋯ Add update, Report as fake |
| OPEN, reporter | Ask friends on WhatsApp | ⋯ Add update, Close this SOS |
| GOING, helper, not reached | I've reached | Directions; ⋯ Add update, I can't go anymore, It's safe, no vet needed |
| GOING, helper, reached | I took it to a vet | Add update; ⋯ It's safe, no vet needed, I can't go anymore |
| AT_VET, helper or reporter | It's safe now | ⋯ Add update |
| GOING, reporter | Add update | ⋯ It's safe now |
| SAFE / CLOSED | none (read only, safe note shown) | ⋯ Share |
| ADMIN, flagged | Keep, it's real | Remove (outlined) |
| ADMIN, removed | Restore | - |
| Not logged in | Log in to help | - |

## 4. Database (MySQL `jeevsetu_db`, JPA `ddl-auto=update`)

Enums are stored as strings (`@Enumerated(EnumType.STRING)`).

**users**: id BIGINT PK, name VARCHAR(40), email VARCHAR(60) UNIQUE NOT NULL, password VARCHAR(100) (BCrypt), phone VARCHAR(10), city VARCHAR(40), address VARCHAR(200) NULL, role VARCHAR(10) (USER/ADMIN), verified BOOLEAN, active BOOLEAN default true, demo_account BOOLEAN, latitude DOUBLE NULL, longitude DOUBLE NULL, location_name VARCHAR(80) NULL, created_at DATETIME.

**rescue_cases**: id PK, animal VARCHAR(10), animal_other VARCHAR(40) NULL, problem VARCHAR(12), urgency VARCHAR(10), status VARCHAR(8), note VARCHAR(300) NULL, address VARCHAR(200) NULL, landmark VARCHAR(80) NULL, city VARCHAR(40), latitude DOUBLE, longitude DOUBLE, photo_id BIGINT NULL (plain column, **no** JPA relation, so lists never load BLOBs), reporter_id FK users, helper_id FK users NULL, reached BOOLEAN, clinic_id FK clinics NULL, clinic_other VARCHAR(100) NULL, close_reason VARCHAR(16) NULL, safe_note VARCHAR(300) NULL, removed BOOLEAN, removed_reason VARCHAR(200) NULL, flag_count INT, reviewed BOOLEAN, demo BOOLEAN, created_at, updated_at, going_at, reached_at, at_vet_at, safe_at, closed_at (DATETIME NULL). reporter/helper/clinic are `@ManyToOne(fetch = LAZY)` and are turned into PersonDto / small clinic objects in a CaseDto mapper.

**case_updates**: id PK, case_id FK, user_id FK, text VARCHAR(500), photo_id BIGINT NULL, type VARCHAR(6) (UPDATE/STATUS), created_at.

**case_flags**: id PK, case_id FK, user_id FK, reason VARCHAR(200) NULL, created_at; UNIQUE(case_id, user_id).

**clinics**: id PK, name VARCHAR(80), type VARCHAR(10) (GOVT/PRIVATE/NGO/GAUSHALA), area VARCHAR(40), address VARCHAR(200), city VARCHAR(40), phone VARCHAR(16), latitude, longitude, open24h BOOLEAN, demo BOOLEAN.

**helplines**: id PK, name VARCHAR(60), kind VARCHAR(16), city VARCHAR(40) ("All India" allowed), phone VARCHAR(16), demo BOOLEAN.

**photos**: id PK, content_type VARCHAR(30), data LONGBLOB, created_at.

**notifications**: id PK, user_id FK, message VARCHAR(200), link VARCHAR(100), seen BOOLEAN, created_at.

**otp_codes**: id PK, email VARCHAR(60), code VARCHAR(6), purpose VARCHAR(16), expires_at (10 min), used BOOLEAN, attempts INT (max 5), created_at.

Total 9 tables.

## 5. Demo data (DemoData, runs only when `users` is empty; sets a `ready` flag when done; a filter returns 503 until ready)

Times are "now minus N hours". All demo users have `demoAccount=true` (no emails sent), `verified=true`.

### 5.1 Users (10), password Name@123

| Name | Email | Role | City | Saved location (lat, lng) |
|---|---|---|---|---|
| Vineet Girase | vineet@gmail.com / Vineet@123 | ADMIN | Badlapur | 19.1551, 73.2650 |
| Amit Shah | amit@gmail.com / Amit@123 | USER | Thane | 19.1860, 72.9750 |
| Priya Patil | priya@gmail.com | USER | Mumbai | 19.0860, 72.9081 |
| Rohit Jadhav | rohit@gmail.com | USER | Mumbai | 19.1440, 72.9370 |
| Sneha Kulkarni | sneha@gmail.com | USER | Mumbai | 19.2290, 72.8573 |
| Karan Mehta | karan@gmail.com | USER | Pune | 18.5308, 73.8475 |
| Pooja Deshmukh | pooja@gmail.com | USER | Nashik | 19.9990, 73.7807 |
| Neha Joshi | neha@gmail.com | USER | Dombivli | 19.2183, 73.0868 |
| Suresh Pawar | suresh@gmail.com | USER | Kalyan | 19.2437, 73.1355 |
| Anjali More | anjali@gmail.com | USER | Pune | 18.5913, 73.7389 |

Phones: 9000000001 ... 9000000010 (private, never shown publicly).

### 5.2 Rescue cases (28)

Photos: the 10 files in `resources/demo-photos` are saved once each (10 photo rows) and reused. "-" = no photo.

| # | Animal | Problem | Urgency | Status | Place, city | lat, lng | Reporter | Helper | Photo | Hours ago | Extra |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Dog | BLEEDING | EMERGENCY | OPEN | Thane station east, Thane | 19.1863, 72.9762 | Amit | - | dog-1 | 0.5 | |
| 2 | Cow | ACCIDENT | EMERGENCY | OPEN | Teen Hath Naka, Thane | 19.1925, 72.9612 | Priya | - | cow-1 | 1 | |
| 3 | Cat | TRAPPED | HELP | OPEN | Bhandup West, Mumbai | 19.1440, 72.9370 | Rohit | - | cat-1 | 2 | |
| 4 | Bird | TRAPPED | HELP | OPEN | Dadar flyover, Mumbai | 19.0178, 72.8478 | Sneha | - | bird-1 | 3 | note: kite thread |
| 5 | Other: Snake | TRAPPED | EMERGENCY | OPEN | Kothrud, Pune | 18.5074, 73.8077 | Karan | - | - | 1.5 | wild |
| 6 | Goat | CANT_WALK | HELP | OPEN | Panchavati, Nashik | 20.0063, 73.7910 | Pooja | - | goat-1 | 5 | |
| 7 | Dog | SKIN | HELP | OPEN | Dombivli East | 19.2183, 73.0868 | Neha | - | dog-2 | 20 | |
| 8 | Monkey | ACCIDENT | EMERGENCY | OPEN | Lonavala | 18.7546, 73.4062 | Suresh | - | - | 4 | wild |
| 9 | Dog | WEAK | HELP | OPEN | Andheri, Mumbai | 19.1197, 72.8464 | Anjali | - | dog-3 | 6 | flagCount 3 (Rohit, Sneha, Neha) |
| 10 | Cat | SICK | HELP | OPEN | Vashi, Navi Mumbai | 19.0771, 72.9988 | Rohit | - | cat-2 | 30 | removed: "Same SOS posted twice" |
| 11 | Other: Buffalo | SICK | HELP | OPEN | Panvel | 18.9894, 73.1175 | Karan | - | - | 8 | flagCount 1 (Amit) |
| 12 | Dog | ACCIDENT | EMERGENCY | GOING | Kalyan station | 19.2437, 73.1355 | Priya | Amit | dog-1 | 1 | not reached |
| 13 | Cow | BLEEDING | EMERGENCY | GOING | Badlapur East | 19.1600, 73.2680 | Suresh | Rohit | cow-2 | 2 | reached |
| 14 | Cat | CANT_WALK | HELP | GOING | Mulund West, Mumbai | 19.1726, 72.9565 | Neha | Sneha | cat-1 | 3 | not reached |
| 15 | Horse | WEAK | HELP | GOING | Nashik Road | 19.9473, 73.8418 | Pooja | Karan | horse-1 | 7 | reached |
| 16 | Bird | UNCONSCIOUS | EMERGENCY | GOING | Shivajinagar, Pune | 18.5308, 73.8475 | Karan | Anjali | bird-1 | 1 | not reached |
| 17 | Dog | BLEEDING | EMERGENCY | AT_VET | Ghatkopar, Mumbai | 19.0860, 72.9081 | Amit | Priya | dog-2 | 10 | clinic #5 |
| 18 | Goat | SICK | HELP | AT_VET | Ambernath | 19.2090, 73.1860 | Rohit | Suresh | goat-1 | 14 | clinicOther "Ambernath gaushala" |
| 19 | Other: Donkey | CANT_WALK | HELP | AT_VET | Hinjewadi, Pune | 18.5913, 73.7389 | Anjali | Karan | - | 22 | clinic #13 |
| 20 | Cat | ACCIDENT | EMERGENCY | AT_VET | Borivali, Mumbai | 19.2290, 72.8573 | Sneha | Neha | cat-2 | 9 | clinic #7 |
| 21 | Dog | SKIN | HELP | SAFE | Bandra, Mumbai | 19.0544, 72.8406 | Priya | Amit | dog-3 | 48 | via clinic #6 |
| 22 | Cow | SICK | HELP | SAFE | CBS, Nashik | 19.9990, 73.7807 | Pooja | Suresh | cow-1 | 72 | via clinic #15 |
| 23 | Bird | TRAPPED | HELP | SAFE | Kurla, Mumbai | 19.0656, 72.8792 | Neha | Rohit | bird-1 | 26 | no vet, safe note |
| 24 | Monkey | BLEEDING | EMERGENCY | SAFE | Pune station | 18.5286, 73.8743 | Karan | Anjali | - | 96 | via clinic #12 |
| 25 | Other: Tortoise | WEAK | HELP | SAFE | Upvan lake, Thane | 19.2183, 72.9781 | Amit | Sneha | - | 120 | no vet |
| 26 | Dog | WEAK | HELP | CLOSED | CSMT, Mumbai | 18.9398, 72.8355 | Rohit | - | dog-1 | 50 | ANIMAL_GONE |
| 27 | Other: Peacock | TRAPPED | HELP | CLOSED | Dombivli West | 19.2235, 73.0790 | Suresh | - | - | 75 | ALREADY_HELPED, wild |
| 28 | Cat | WEAK | HELP | CLOSED | Ghodbunder Road, Thane | 19.2585, 72.9681 | Sneha | - | cat-1 | 140 | WRONG_REPORT |

Totals: OPEN 11 (1 removed, 2 flagged), GOING 5, AT_VET 4, SAFE 5, CLOSED 3. Animals: dog 7, cat 5, cow 3, bird 3, goat 2, monkey 2, horse 1, other 5. Notes and landmarks are short and real-sounding ("Near the tea stall", "Below the foot bridge"). Amit (demo user) has 3 reports and 2 helps, so My SOS is full on first login.

### 5.3 Updates (~35)

Every case gets a STATUS "SOS sent". Each GOING / AT_VET / SAFE case gets the matching STATUS lines ("Amit is going to help", "Amit reached the spot", "Taken to <clinic>", "Marked safe") at sensible times, plus 1-2 UPDATE texts, 4 of them with a photo (reuse demo photos), e.g. "Wound covered with a clean cloth, waiting for the auto." Open cases 1, 3, 9 get one UPDATE from a passer-by ("Still here, near the bus stop").

### 5.4 Clinics (15, all `demo=true`, phones 90000001NN)

| # | Name | Type | Area, city | lat, lng | 24x7 |
|---|---|---|---|---|---|
| 1 | Thane Animal Care Clinic | PRIVATE | Naupada, Thane | 19.1950, 72.9700 | yes |
| 2 | Thane Govt Vet Dispensary | GOVT | Wagle Estate, Thane | 19.2040, 72.9580 | no |
| 3 | Ghodbunder Paws Shelter | NGO | Ghodbunder Road, Thane | 19.2500, 72.9700 | yes |
| 4 | Bhandup Pet Hospital | PRIVATE | Bhandup West, Mumbai | 19.1460, 72.9350 | no |
| 5 | Ghatkopar Vet Clinic | PRIVATE | Ghatkopar East, Mumbai | 19.0800, 72.9100 | yes |
| 6 | Parel Govt Animal Hospital | GOVT | Parel, Mumbai | 19.0000, 72.8410 | yes |
| 7 | Borivali Animal Rescue Home | NGO | Borivali West, Mumbai | 19.2300, 72.8500 | no |
| 8 | Kalyan Gaushala | GAUSHALA | Kalyan West | 19.2400, 73.1250 | no |
| 9 | Dombivli Pet Care | PRIVATE | Dombivli East | 19.2150, 73.0900 | no |
| 10 | Badlapur Vet Clinic | PRIVATE | Badlapur West | 19.1550, 73.2550 | no |
| 11 | Vashi Animal Clinic | PRIVATE | Sector 17, Vashi | 19.0760, 73.0000 | yes |
| 12 | Pune Govt Vet Hospital | GOVT | Aundh, Pune | 18.5600, 73.8070 | yes |
| 13 | Hinjewadi Pet Clinic | PRIVATE | Hinjewadi, Pune | 18.5900, 73.7400 | no |
| 14 | Kothrud Animal Shelter | NGO | Kothrud, Pune | 18.5050, 73.8100 | no |
| 15 | Nashik Panchavati Gaushala | GAUSHALA | Panchavati, Nashik | 20.0050, 73.7950 | no |

### 5.5 Helplines (8)

Real public numbers (demo=false): Emergency 112 (All India), Fire brigade 101 (All India). Demo rows (demo=true, phone 90000002NN): Thane animal helpline, Mumbai animal helpline, Pune animal helpline, Nashik animal helpline, Maharashtra forest dept (wild animals, demo), Kalyan-Dombivli rescue group. No real NGO names or logos; no partnership claims.

## 6. Validation per form (same rules front and back, messages in API.md section 11)

| Form | Fields |
|---|---|
| Register | name, email, phone, city, password, confirm password (frontend only: "Passwords do not match.") |
| Verify / reset code | code (6 digits) |
| Login | email (valid), password (required only; no pattern on login) |
| Forgot | email |
| Reset | code, newPassword (rule), confirm |
| Edit profile | name, phone, city, address (optional, max 200) |
| Change password | oldPassword (required), newPassword (rule, not same as old), confirm |
| Location | latitude/longitude ranges, locationName max 80 |
| Report | animal (required), animalOther (when OTHER), problem (required), urgency (required), note max 300, address max 200, landmark max 80, lat/lng required ("Pick the place on the map."), photo type + 5 MB |
| Add update | text 2-500, photo optional |
| Took to vet | clinicId or clinicOther (2-100), exactly one ("Pick a clinic or type its name.") |
| Safe | note max 300 |
| Close | reason required |
| Report as fake | reason max 200 |
| Admin remove | reason 3-200 |
| Clinic | name 3-80, type, area 2-40, address 5-200, city, phone, lat/lng, open24h |
| Helpline | name 3-60, kind, city, phone |

Backend: `dto/Forms.java` holds the regex/size constants and one record per form with `@NotBlank`, `@Pattern`, `@Size`, `@DecimalMin/@DecimalMax`; controllers use `@Valid`. One `@RestControllerAdvice` returns `{message}`. Frontend: `src/rules.js` exports the same rules as react-hook-form objects; errors show under each field in red-free dark text style from the preview.

## 7. Build pieces (from Paw Friends, adapted)

Backend: JWT + BCrypt SecurityConfig, OtpService (6 digits, 10 min, 5 tries, 60 s resend), EmailService (Gmail SMTP from `secret.properties`, git-ignored), DemoData + ready flag + 503 filter, `application-demo.properties` (H2 MODE=MySQL, `app.demo.show-code=true`), H2 dependency, Dockerfile, render.yaml, CORS from `app.cors-origins` property, README. A `Geo.java` helper with `distanceKm(lat1, lng1, lat2, lng2)` (Haversine). A `CaseMapper` that builds CaseDto / UpdateDto / PersonDto.

Frontend: `api.js` (BASE from `import.meta.env.BASE_URL` / `VITE_API`, fetchWithWakeUp, readFast + `public/snapshot.json`), `rules.js`, `meta.js` (enums, labels, tips), `ui.jsx` (Tracker, MiniTrack, Fold, Timeline, Sheet, Pick, Segments, Thumb, CaseRow, Row, Empty, SectionHead, TabBar), `shell.jsx` (Toasts, LocationHeader/Sheet, RadiusSheet), `map.jsx` (CaseMap, PickMap), `camera.jsx`, `geo.js` (Nominatim search, 1 request per second, `User-Agent` not needed in browser), `select.js`, `CasePhoto.jsx` (tall photos whole on a blurred copy). Fix the toast.jsx `type` bug. Never use class names `.row`, `.collapse`, `.toast`, `.card`, `.progress`. `vite.config.js` base from `VITE_BASE`. GitHub Pages workflow.

## 8. Test checklist

Backend (curl / Postman, plus a few `@SpringBootTest` + MockMvc tests):
- [ ] `/api/ping` 200; other endpoints 503 until ready, then 200.
- [ ] Register with a weak password → 400 with the password message; good data → 200 + email sent (real Gmail on local) / devCode in demo profile.
- [ ] Verify with wrong code 5 times → locked; right code → token.
- [ ] Login unknown email and wrong password both → 401 "Wrong email or password."; unverified → 403 NOT_VERIFIED; blocked → 403.
- [ ] Forgot password with unknown email → same 200 message, no devCode.
- [ ] GET /api/cases without token works and has **no** email/phone/address anywhere (search the JSON for "@gmail").
- [ ] GET /api/cases?lat&lng: EMERGENCY first then nearest; `radiusKm=5` from Thane returns only Thane cases; removed case 10 never listed.
- [ ] List queries do not load photo BLOBs (check SQL log: no select on photos for lists).
- [ ] POST /api/cases with and without photo; with a 6 MB file → 413; a .gif → 400; OTHER without animalOther → 400; response has code JS-xxxx and `alerted`.
- [ ] State machine: reporter cannot help own case (403); second helper → 409; reached before help → 409; at-vet before reached → 409; release → OPEN; safe from OPEN → 409; close from GOING → 409; updates on SAFE → 409; actions on removed → 409.
- [ ] Flag: own case 403, twice 409, after keep 409; admin sees flagCount, user sees 0.
- [ ] Admin endpoints with USER token → 403; without token → 401; remove/restore/keep work; cannot block self.
- [ ] Clinics nearest first; deleting a clinic keeps the name on old cases.
- [ ] Notifications: helper actions notify reporter and back; count/seen work.

Frontend (Playwright, Chrome, 390 x 844 touch, and 1280 wide):
- [ ] Welcome → Register → code (demo code visible in demo mode) → Home.
- [ ] Demo buttons log in Vineet (admin tabs) and Amit (user tabs).
- [ ] Every form shows the right message under the field for empty / bad input before calling the API.
- [ ] Report all 4 steps with a gallery photo, with Skip, with Other "Snake"; Find on map moves the pin; SOS sent shows code + alerted count; Track opens the case.
- [ ] Case page main button changes correctly through help → reached → at vet → safe (log in as two users); ⋯ menu items appear only for the right person.
- [ ] Wild animal case shows "Keep a distance" and no handling tips. No medicine names anywhere (grep the built JS for "mg", "tablet", "dose").
- [ ] Nearby list/map toggle, radius filter, segment counts match `/api/cases/counts`.
- [ ] My SOS tabs and counts; Profile edit, change password, log out; location sheet saves.
- [ ] Clinics, Help, Quick check, Helplines (demo numbers have no Call button).
- [ ] Admin: stats, flagged list, keep, remove (reporter sees "Removed by admin" in My SOS), restore, users block (blocked user is logged out on next call), clinic add/edit/delete.
- [ ] Each screen has at most one filled primary button; tap targets ≥ 44 px; no horizontal scroll at 390 px; no console errors.
- [ ] Backend stopped → friendly "waking up" message, saved copy shown (readFast).
