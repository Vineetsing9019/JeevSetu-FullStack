# JeevSetu front end (React)

The React app for [JeevSetu](../README.md), the animal emergency SOS app. Phone-first: one job and one big
main button per screen, extras behind ⋯, a bottom tab bar. On a laptop it shows inside a phone frame.

| | |
|---|---|
| Library | React 19 |
| Build tool | Vite |
| Routing | React Router 7 (`BrowserRouter`, routes in `App.jsx`) |
| Forms | React Hook Form, rules in `src/rules.js` (the same as the back end's `Forms.java`) |
| Maps | Leaflet + react-leaflet with free OpenStreetMap tiles |
| Styling | Plain CSS: `src/base.css` + `src/app.css` (no UI framework) |
| Port | **5176** |

## Run
```bash
npm install
npm run dev
```
Open http://localhost:5176. The back end must be running on port 8086.

The API address is in `.env` (default `http://localhost:8086`):
```
VITE_API_URL=http://localhost:8086
```
Build: `npm run build` (output in `dist/`). For GitHub Pages the workflow sets `VITE_BASE=/JeevSetu-FullStack/`.

## Folder structure
```
src/
├── main.jsx        starts React (router + login state)
├── App.jsx         all routes (guest, everyone, user, admin)
├── api.js          fetch helper: adds the JWT token, waits while the free server wakes up,
│                   shows guests a saved copy if the server is slow (then loads again)
├── auth.jsx        AuthContext: the logged-in user and token (localStorage)
├── location.jsx    where you are (GPS or a picked place) and the radius
├── pulse.jsx       bell count and the Nearby badge, checked every 30 s
├── rules.js        every form rule and message
├── ui.jsx          buttons, rows, sheets, tags, tracker, timeline, tab bar
├── shell.jsx       location header, location / radius sheets, WhatsApp share, waking bar
├── map.jsx         SOS map and the pick-a-place map
├── camera.jsx      camera view for the photo
├── photo.js        makes photos smaller before upload
├── geo.js, meta.js distances, demo places, animal / problem / first-aid text
├── components/     CodeBoxes (6-digit code), ConfirmModal, Protected, ErrorBoundary, GuestLinks
└── pages/          Welcome, Login, Register, Verify, Forgot, Reset, Home, Report, Sent, CaseDetails,
                    Mine, Nearby, Notifications, Profile, EditProfile, ChangePassword, Clinics,
                    ClinicDetails, Help, QuickCheck, Helplines, NotFound
                    admin/  Flagged, Users, AdminClinics, AdminHelplines
```

## React concepts used
- **Components and props**: `CaseRow`, `Tracker`, `Sheet`, `Button` are reused on many pages
- **useState / useEffect / useCallback**: load data when a page opens; refresh every 30 s with `setInterval` + cleanup
- **Context API**: login (`auth.jsx`), location (`location.jsx`), counts (`pulse.jsx`), banners (`toast.jsx`)
- **React Router**: `useParams` for `/case/:id`, `useSearchParams` for `/report?step=2` and `/nearby?view=map`
- **Protected routes**: user and admin pages check the login and the role
- **React Hook Form**: `register`, `handleSubmit`, `trigger` per wizard step, error under each field
- **Browser APIs**: geolocation, the camera, `URL.createObjectURL` for photo previews (freed again)
