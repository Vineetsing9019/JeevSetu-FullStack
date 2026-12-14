// Every screen of the app and who can open it. On a laptop the app shows inside a phone frame.
import { useEffect, useState } from 'react';
import { Route, Routes, useLocation } from 'react-router-dom';
import { LayerCtx } from './ui';
import { ToastProvider, useToast } from './toast';
import { LocationProvider } from './location';
import { PulseProvider } from './pulse';
import { WakingBar } from './shell';
import Protected, { GuestOnly } from './components/Protected';

import Welcome from './pages/Welcome';
import Login from './pages/Login';
import Register from './pages/Register';
import Verify from './pages/Verify';
import Forgot from './pages/Forgot';
import Reset from './pages/Reset';
import Home from './pages/Home';
import Report from './pages/Report';
import Sent from './pages/Sent';
import CaseDetails from './pages/CaseDetails';
import Mine from './pages/Mine';
import Nearby from './pages/Nearby';
import Clinics from './pages/Clinics';
import ClinicDetails from './pages/ClinicDetails';
import Help from './pages/Help';
import QuickCheck from './pages/QuickCheck';
import Helplines from './pages/Helplines';
import Notifications from './pages/Notifications';
import Profile from './pages/Profile';
import EditProfile from './pages/EditProfile';
import ChangePassword from './pages/ChangePassword';
import NotFound from './pages/NotFound';
import Flagged from './pages/admin/Flagged';
import Users from './pages/admin/Users';
import AdminClinics from './pages/admin/AdminClinics';
import AdminHelplines from './pages/admin/AdminHelplines';

const user = (el) => <Protected>{el}</Protected>;
const admin = (el) => <Protected adminOnly>{el}</Protected>;
const guest = (el) => <GuestOnly>{el}</GuestOnly>;

// A warning passed by a redirect as state.alert (e.g. "That page is for admins only.") is shown as a red banner.
// (state.notice is different: Verify and Reset show it inside the page.)
function RedirectNotice() {
  const location = useLocation();
  const toast = useToast();
  useEffect(() => {
    if (location.state?.alert) toast.show(location.state.alert, 'danger');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [location.state]);
  return null;
}

export default function App() {
  const [layer, setLayer] = useState(null);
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
