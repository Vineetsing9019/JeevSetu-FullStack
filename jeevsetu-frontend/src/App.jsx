// Every screen of the app and who can open it. On a laptop the app shows inside a phone frame.
import { lazy, Suspense, useEffect, useRef, useState } from 'react';
import { Route, Routes, useLocation } from 'react-router-dom';
import { LayerCtx } from './ui';
import { ToastProvider, useToast } from './toast';
import { LocationProvider } from './location';
import { PulseProvider } from './pulse';
import { WakingBar } from './shell';
import Protected, { GuestOnly } from './components/Protected';
import { Loading } from './ui';

// Faster first screen: only Welcome, Login and Home are in the first download.
// Every other page is its own small file, fetched in the background right after
// the first screen shows, so opening a page later is still instant.
const loaders = [];
const mapLoaders = []; // pages with a map (Leaflet is the biggest file): only fetched early for a logged-in user
function page(load, hasMap = false) {
  (hasMap ? mapLoaders : loaders).push(load);
  return lazy(load);
}
function preloadPages() {
  const idle = window.requestIdleCallback || ((fn) => setTimeout(fn, 1500));
  const list = localStorage.getItem('token') ? [...loaders, ...mapLoaders] : loaders;
  // a little after the first screen, one page at a time, so the phone never freezes
  setTimeout(() => {
    let i = 0;
    const next = () => {
      if (i >= list.length) return;
      list[i++]().catch(() => {});
      idle(next);
    };
    idle(next);
  }, 2000);
}

import Welcome from './pages/Welcome';
import Login from './pages/Login';
const Register = page(() => import('./pages/Register'));
const Verify = page(() => import('./pages/Verify'));
const Forgot = page(() => import('./pages/Forgot'));
const Reset = page(() => import('./pages/Reset'));
import Home from './pages/Home';
const Report = page(() => import('./pages/Report'), true);
const Sent = page(() => import('./pages/Sent'));
const CaseDetails = page(() => import('./pages/CaseDetails'), true);
const Mine = page(() => import('./pages/Mine'));
const Nearby = page(() => import('./pages/Nearby'), true);
const Clinics = page(() => import('./pages/Clinics'));
const ClinicDetails = page(() => import('./pages/ClinicDetails'), true);
const Help = page(() => import('./pages/Help'));
const QuickCheck = page(() => import('./pages/QuickCheck'));
const Helplines = page(() => import('./pages/Helplines'));
const Notifications = page(() => import('./pages/Notifications'));
const Profile = page(() => import('./pages/Profile'));
const EditProfile = page(() => import('./pages/EditProfile'));
const ChangePassword = page(() => import('./pages/ChangePassword'));
import NotFound from './pages/NotFound';
const Flagged = page(() => import('./pages/admin/Flagged'));
const Users = page(() => import('./pages/admin/Users'));
const AdminClinics = page(() => import('./pages/admin/AdminClinics'), true);
const AdminHelplines = page(() => import('./pages/admin/AdminHelplines'));

const user = (el) => <Protected>{el}</Protected>;
const admin = (el) => <Protected adminOnly>{el}</Protected>;
const guest = (el) => <GuestOnly>{el}</GuestOnly>;

// A warning passed by a redirect as state.alert (e.g. "That page is for admins only.") is shown as a red banner.
// (state.notice is different: Verify and Reset show it inside the page.)
function RedirectNotice() {
  const location = useLocation();
  const toast = useToast();
  const shown = useRef('');
  useEffect(() => {
    // once per visit of that page (closing a sheet or pressing Back to it must not show it again)
    if (location.state?.alert && shown.current !== location.key) {
      shown.current = location.key;
      toast.show(location.state.alert, 'danger');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [location.state]);
  return null;
}

export default function App() {
  const [layer, setLayer] = useState(null);
  useEffect(preloadPages, []);
  return (
    <div className="stage">
      <div className="device">
        <LayerCtx.Provider value={layer}>
          <ToastProvider>
            <LocationProvider>
              <PulseProvider>
                <div className="app-root">
                  <WakingBar />
                  <RedirectNotice />
                  <Suspense fallback={<Loading />}>
                  <Routes>
                    {/* guests */}
                    <Route path="/welcome" element={guest(<Welcome />)} />
                    <Route path="/login" element={guest(<Login />)} />
                    <Route path="/register" element={guest(<Register />)} />
                    <Route path="/verify" element={guest(<Verify />)} />
                    <Route path="/forgot" element={guest(<Forgot />)} />
                    <Route path="/reset" element={guest(<Reset />)} />

                    {/* open to everyone (a shared WhatsApp link opens the SOS without an account) */}
                    <Route path="/case/:id" element={<CaseDetails />} />
                    <Route path="/clinics" element={<Clinics />} />
                    <Route path="/clinics/:id" element={<ClinicDetails />} />
                    <Route path="/help" element={<Help />} />
                    <Route path="/help/check" element={<QuickCheck />} />
                    <Route path="/helplines" element={<Helplines />} />

                    {/* login needed */}
                    <Route path="/" element={user(<Home />)} />
                    <Route path="/report" element={user(<Report />)} />
                    <Route path="/sent/:id" element={user(<Sent />)} />
                    <Route path="/mine" element={user(<Mine />)} />
                    <Route path="/nearby" element={user(<Nearby />)} />
                    <Route path="/notifications" element={user(<Notifications />)} />
                    <Route path="/profile" element={user(<Profile />)} />
                    <Route path="/profile/edit" element={user(<EditProfile />)} />
                    <Route path="/profile/password" element={user(<ChangePassword />)} />

                    {/* admin only */}
                    <Route path="/admin/flagged" element={admin(<Flagged />)} />
                    <Route path="/admin/users" element={admin(<Users />)} />
                    <Route path="/admin/clinics" element={admin(<AdminClinics />)} />
                    <Route path="/admin/helplines" element={admin(<AdminHelplines />)} />

                    <Route path="*" element={<NotFound />} />
                  </Routes>
                  </Suspense>
                  <div id="app-layer" ref={setLayer} />
                </div>
              </PulseProvider>
            </LocationProvider>
          </ToastProvider>
        </LayerCtx.Provider>
      </div>
    </div>
  );
}
