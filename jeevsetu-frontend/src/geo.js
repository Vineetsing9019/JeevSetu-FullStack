// Location helpers. All free: browser GPS, OpenStreetMap search (Nominatim) and Google Maps links.
// The distance itself is worked out on the server (Haversine in Geo.java) and comes as distanceKm.

// 0.8 -> "800 m", 3.24 -> "3.2 km", 27.6 -> "28 km"
export function fmtKm(km) {
  if (km == null) return '';
  if (km < 1) return Math.max(100, Math.round(km * 10) * 100) + ' m';
  if (km < 10) return km.toFixed(1) + ' km';
  return Math.round(km) + ' km';
}

// "2026-12-14T10:30:00" -> "25 min ago"
export function timeAgo(value) {
  if (!value) return '';
  const s = Math.max(0, (Date.now() - new Date(value).getTime()) / 1000);
  if (s < 60) return 'just now';
  const m = Math.floor(s / 60);
  if (m < 60) return m + ' min ago';
  const h = Math.floor(m / 60);
  if (h < 24) return h + ' h ago';
  const d = Math.floor(h / 24);
  return d === 1 ? 'yesterday' : d + ' days ago';
}

// Google Maps links (free, no API key). On a phone they open the Maps app.
export const mapLink = (lat, lng) => `https://www.google.com/maps?q=${Number(lat).toFixed(6)},${Number(lng).toFixed(6)}`;
export const directionsLink = (lat, lng) =>
  `https://www.google.com/maps/dir/?api=1&destination=${Number(lat).toFixed(6)},${Number(lng).toFixed(6)}`;

// Demo places for the location sheet (when GPS is blocked, or to try the app from another town)
export const PLACES = [
  { id: 'badlapur', name: 'Badlapur station', lat: 19.1666, lng: 73.2389 },
  { id: 'ambernath', name: 'Ambernath station', lat: 19.209, lng: 73.1856 },
  { id: 'kalyan', name: 'Kalyan station', lat: 19.2353, lng: 73.1305 },
  { id: 'dombivli', name: 'Dombivli station', lat: 19.2183, lng: 73.0868 },
  { id: 'thane', name: 'Thane station', lat: 19.186, lng: 72.9757 },
  { id: 'mulund', name: 'Mulund station', lat: 19.172, lng: 72.9565 },
  { id: 'bhandup', name: 'Bhandup station', lat: 19.144, lng: 72.937 },
  { id: 'ghatkopar', name: 'Ghatkopar station', lat: 19.086, lng: 72.9081 },
  { id: 'dadar', name: 'Dadar station', lat: 19.0186, lng: 72.8424 },
  { id: 'andheri', name: 'Andheri station', lat: 19.1197, lng: 72.8464 },
  { id: 'borivali', name: 'Borivali station', lat: 19.229, lng: 72.8573 },
  { id: 'vashi', name: 'Vashi station', lat: 19.0631, lng: 72.9989 },
  { id: 'panvel', name: 'Panvel station', lat: 18.9894, lng: 73.1215 },
  { id: 'lonavala', name: 'Lonavala station', lat: 18.7546, lng: 73.4062 },
  { id: 'pune', name: 'Pune station', lat: 18.5286, lng: 73.8743 },
  { id: 'nashik', name: 'Nashik CBS', lat: 19.999, lng: 73.7807 },
];
export const DEFAULT_PLACE = PLACES[4]; // Thane station

// Browser location (works on localhost or https). timeout = how long to wait for the GPS, in ms.
export function getBrowserLocation(timeout = 12000) {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) {
      reject(new Error('This browser cannot share location.'));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ lat: p.coords.latitude, lng: p.coords.longitude, accuracy: Math.round(p.coords.accuracy) }),
      (e) => reject(new Error(e.code === 1 ? 'Location permission was blocked.' : 'Could not find your location.')),
      { enableHighAccuracy: true, timeout, maximumAge: 60000 },
    );
  });
}

// OpenStreetMap asks for at most 1 search per second, so we wait if the last one was too close.
let lastSearch = 0;
async function politeWait() {
  const wait = lastSearch + 1100 - Date.now();
  if (wait > 0) await new Promise((res) => setTimeout(res, wait));
  lastSearch = Date.now();
}

// Typed address -> point on the map (India only). Returns null when nothing is found.
export async function findAddress(text) {
  await politeWait();
  const url = `https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=in&q=${encodeURIComponent(text)}`;
  const res = await fetch(url, { headers: { Accept: 'application/json' } });
  if (!res.ok) throw new Error('search failed');
  const list = await res.json();
  if (!list.length) return null;
  return { lat: Number(list[0].lat), lng: Number(list[0].lon), label: list[0].display_name };
}

// Point -> city name (for the SOS). Gives up after 4 seconds and returns '' (the server then uses the profile city).
export async function findCity(lat, lng) {
  try {
    await politeWait();
    const url = `https://nominatim.openstreetmap.org/reverse?format=json&zoom=10&lat=${lat}&lon=${lng}`;
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 4000);
    const res = await fetch(url, { headers: { Accept: 'application/json' }, signal: ctrl.signal });
    clearTimeout(timer);
    if (!res.ok) return '';
    const data = await res.json();
    const a = data.address || {};
    const city = a.city || a.town || a.village || a.county || a.state_district || '';
    // keep only letters, spaces and dots, like the server's city rule
    return city.replace(/[^A-Za-z .]/g, '').trim().slice(0, 40);
  } catch {
    return '';
  }
}
