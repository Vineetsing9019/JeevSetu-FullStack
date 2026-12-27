import { createContext, useContext, useEffect, useRef, useState } from 'react';
import { api } from './api';
import { useAuth } from './auth';
import { DEFAULT_PLACE, findPlace, getBrowserLocation } from './geo';

// Where the user is (the "viewer") and how far they want to see SOS (radius in km, 0 = any distance).
// Kept in the browser so a refresh keeps it. When a logged-in user picks a place, it is also
// saved on the server (PUT /api/me/location) so "people near" alerts reach them.
const LocationContext = createContext(null);

function savedViewer() {
  const saved = localStorage.getItem('js-viewer');
  return saved ? JSON.parse(saved) : null;
}

// metres between two points (straight line; good enough to tell "moved" from "same place")
function metresApart(a, b) {
  const rad = Math.PI / 180;
  const x = (b.lng - a.lng) * rad * Math.cos(((a.lat + b.lat) / 2) * rad);
  const y = (b.lat - a.lat) * rad;
  return Math.sqrt(x * x + y * y) * 6371000;
}

// true only when the person already allowed location for this site (so asking again shows no pop-up)
async function locationAllowed() {
  try {
    return (await navigator.permissions.query({ name: 'geolocation' })).state === 'granted';
  } catch {
    return false;
  }
}

export function LocationProvider({ children }) {
  const { user, updateUser } = useAuth();
  // A "live" place saved on an earlier visit is only the LAST place the phone found, so it starts as
  // real: false (the header then says "Your location", not "Live location"). It becomes live again
  // when the GPS is read in this visit (see refreshLive below).
  const [viewer, setViewerState] = useState(() => {
    const saved = savedViewer();
    // last: this was a GPS reading from an earlier visit (the header says "Last location" until it is read again)
    return saved ? { ...saved, real: false, last: !!saved.real } : { ...DEFAULT_PLACE, real: false };
  });
  const userNow = useRef(user); // the person logged in right now (for code that runs later, like refreshLive)
  useEffect(() => { userNow.current = user; });
  const [radiusKm, setRadiusState] = useState(() => Number(localStorage.getItem('js-radius') ?? 10));
  // false while we only use the default demo place (Thane station): then "100 m from you" would be wrong,
  // so distances are only shown once the person is logged in, used GPS or picked a place
  const [chosen, setChosen] = useState(() => savedViewer() != null);

  function keep(next) {
    localStorage.setItem('js-viewer', JSON.stringify(next));
    setViewerState(next);
    setChosen(true);
  }

  // next = { name, lat, lng, real }
  async function setViewer(next) {
    keep(next);
    if (userNow.current || user) {
      try {
        const saved = await api('/me/location', {
          method: 'PUT',
          body: { latitude: next.lat, longitude: next.lng, locationName: next.name.slice(0, 80) },
        });
        updateUser(saved);
      } catch {
        // the place still works in this browser; the server copy is tried again next time
      }
    }
  }

  // GPS -> viewer, named by its real area ("Kulgaon, Badlapur") like a maps app.
  // Throws an Error with a plain message when blocked.
  async function goLive() {
    const p = await getBrowserLocation();
    const place = await findPlace(p.lat, p.lng);
    await setViewer({
      name: place?.short || 'Your live location',
      address: place?.full || '',
      lat: p.lat,
      lng: p.lng,
      accuracy: p.accuracy,
      real: true,
    });
    return p;
  }

  // "Live location" must stay true. When the app opens, and when the person comes back to it, the GPS
  // is read again quietly: only if location is already allowed (no pop-up), at most once a minute.
  // Moved more than 200 m -> the new place is saved (also on the server, for "SOS near you" alerts).
  // Not moved -> only the "live" mark comes back, nothing is sent to the server.
  const lastCheck = useRef(0);
  const refreshing = useRef(false);
  async function refreshLive() {
    const saved = savedViewer();
    if (!saved?.real || refreshing.current || Date.now() - lastCheck.current < 60000) return;
    if (!(await locationAllowed())) return;
    refreshing.current = true;
    lastCheck.current = Date.now();
    try {
      const p = await getBrowserLocation(8000);
      if (metresApart(saved, p) > 200) {
        const place = await findPlace(p.lat, p.lng);
        await setViewer({ name: place?.short || 'Your live location', address: place?.full || '', lat: p.lat, lng: p.lng, accuracy: p.accuracy, real: true });
      } else {
        setViewerState({ ...saved, accuracy: p.accuracy, real: true });
      }
    } catch {
      // no GPS right now: the header keeps saying "Your location" with the last place
    } finally {
      refreshing.current = false;
    }
  }
  useEffect(() => {
    refreshLive();
    const onShow = () => { if (document.visibilityState === 'visible') refreshLive(); };
    document.addEventListener('visibilitychange', onShow);
    return () => document.removeEventListener('visibilitychange', onShow);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  function setRadius(km) {
    localStorage.setItem('js-radius', String(km));
    setRadiusState(km);
  }

  // After login: if this browser has no place yet, use the place saved on the user's account.
  useEffect(() => {
    if (user && !savedViewer() && user.latitude != null) {
      keep({ name: user.locationName || user.city || 'My place', lat: user.latitude, lng: user.longitude, real: false });
    }
  }, [user]);

  return (
    // knowsPlace: the place on screen is one the person (or their account) really has. A new account with
    // no saved place is NOT placed: Thane station is only where the map starts, so no "100 m from you".
    // needsPlace: logged in but never chose a place -> the app should ask "Where are you?".
    <LocationContext.Provider value={{
      viewer, setViewer, goLive, radiusKm, setRadius,
      knowsPlace: chosen || (!!user && user.latitude != null),
      needsPlace: !!user && !chosen && user.latitude == null,
    }}>
      {children}
    </LocationContext.Provider>
  );
}

export function useViewer() {
  return useContext(LocationContext);
}
