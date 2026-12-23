import { createContext, useContext, useEffect, useState } from 'react';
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

export function LocationProvider({ children }) {
  const { user, updateUser } = useAuth();
  const [viewer, setViewerState] = useState(() => savedViewer() || { ...DEFAULT_PLACE, real: false });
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
    if (user) {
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
    <LocationContext.Provider value={{ viewer, setViewer, goLive, radiusKm, setRadius, knowsPlace: chosen || !!user }}>
      {children}
    </LocationContext.Provider>
  );
}

export function useViewer() {
  return useContext(LocationContext);
}
