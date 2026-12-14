// Maps with Leaflet + OpenStreetMap (free, no API key).
import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import { Circle, MapContainer, Marker, Popup, TileLayer, useMap, useMapEvents } from 'react-leaflet';
import L from 'leaflet';
import { ACTIVE, CLINIC_TYPES, STATUS, URGENCY, animal, caseTitle } from './meta';

const TILE = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
const ATTR = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors';

// Cases and clinics from the API have latitude/longitude; the viewer has lat/lng. This reads both.
const lat = (p) => (p.latitude != null ? p.latitude : p.lat);
const lng = (p) => (p.longitude != null ? p.longitude : p.lng);

// Pin colour = meaning: red emergency, orange needs help, grey done
const caseIcon = (c) => {
  const tone = ACTIVE.includes(c.status) ? (c.urgency === 'EMERGENCY' ? 'critical' : 'serious') : 'done';
  return L.divIcon({
    className: 'pin',
    html: `<div class="pin-dot ${tone}">${animal(c.animal).emoji}</div>`,
    iconSize: [36, 36],
    iconAnchor: [18, 18],
    popupAnchor: [0, -16],
  });
};
const meIcon = L.divIcon({ className: 'pin', html: '<div class="me-dot"></div>', iconSize: [18, 18], iconAnchor: [9, 9] });
const clinicIcon = L.divIcon({ className: 'pin', html: '<div class="clinic-dot">🏥</div>', iconSize: [30, 30], iconAnchor: [15, 15], popupAnchor: [0, -14] });
const sosIcon = L.divIcon({ className: 'pin', html: '<div class="sos-pin">🆘</div>', iconSize: [40, 40], iconAnchor: [20, 20] });

// Zoom the map so every point can be seen
function Fit({ points, maxZoom }) {
  const map = useMap();
  const key = points.map((p) => `${lat(p).toFixed(4)},${lng(p).toFixed(4)}`).join('|');
  useEffect(() => {
    const t = setTimeout(() => {
      map.invalidateSize();
      if (!points.length) return;
      if (points.length === 1) map.setView([lat(points[0]), lng(points[0])], maxZoom);
      else map.fitBounds(L.latLngBounds(points.map((p) => [lat(p), lng(p)])), { padding: [36, 36], maxZoom });
    }, 30);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);
  return null;
}

// still = a small picture of the spot (no dragging or zooming); fill = fills its box.
export function CaseMap({ cases = [], viewer, clinics = [], height = 420, radiusKm = 0, maxZoom = 14, showMe = true, still = false, fill = false }) {
  const points = [...cases, ...clinics, ...(showMe && viewer ? [viewer] : [])];
  const start = points[0] || viewer;
  const lock = still
    ? { dragging: false, zoomControl: false, doubleClickZoom: false, touchZoom: false, boxZoom: false, keyboard: false }
    : {};
  return (
    <div className={`map-box${fill ? ' map-fill' : ''}${still ? ' map-still' : ''}`} style={fill ? undefined : { height }}>
      <MapContainer center={[lat(start), lng(start)]} zoom={still ? maxZoom : 12} scrollWheelZoom={false} {...lock} style={{ height: '100%', width: '100%' }}>
        <TileLayer url={TILE} attribution={ATTR} />
        {showMe && viewer && radiusKm > 0 && (
          <Circle center={[viewer.lat, viewer.lng]} radius={radiusKm * 1000} pathOptions={{ color: '#0F766E', weight: 1, fillOpacity: 0.04 }} />
        )}
        {showMe && viewer && (
          <Marker position={[viewer.lat, viewer.lng]} icon={meIcon}>
            <Popup>You: {viewer.name}</Popup>
          </Marker>
        )}
        {clinics.map((k) => (
          <Marker key={'k' + k.id} position={[lat(k), lng(k)]} icon={clinicIcon}>
            <Popup>
              <strong>{k.name}</strong>
              <br />
              {CLINIC_TYPES[k.type]}{k.open24h ? ' · Open 24x7' : ''}
            </Popup>
          </Marker>
        ))}
        {cases.map((c) => (
          <Marker key={c.id} position={[lat(c), lng(c)]} icon={caseIcon(c)} interactive={!still}>
            {!still && (
              <Popup>
                <strong>{caseTitle(c)}</strong>
                <br />
                {URGENCY[c.urgency]?.label} · {STATUS[c.status]?.label}
                <br />
                <Link to={`/case/${c.id}`}>Open →</Link>
              </Popup>
            )}
          </Marker>
        ))}
        <Fit points={points} maxZoom={maxZoom} />
      </MapContainer>
    </div>
  );
}

function ClickToSet({ onChange }) {
  useMapEvents({ click: (e) => onChange({ lat: e.latlng.lat, lng: e.latlng.lng }) });
  return null;
}
function FollowPin({ value }) {
  const map = useMap();
  useEffect(() => {
    map.setView([value.lat, value.lng], Math.max(map.getZoom(), 15));
  }, [map, value.lat, value.lng]);
  return null;
}

// Report page and admin clinic form: a pin you can drag or move by tapping the map.
// value = { lat, lng }
export function PickMap({ value, onChange, height = 230 }) {
  return (
    <div className="map-box" style={{ height }}>
      <MapContainer center={[value.lat, value.lng]} zoom={16} scrollWheelZoom={false} style={{ height: '100%', width: '100%' }}>
        <TileLayer url={TILE} attribution={ATTR} />
        <Marker
          position={[value.lat, value.lng]}
          icon={sosIcon}
          draggable
          eventHandlers={{ dragend: (e) => { const ll = e.target.getLatLng(); onChange({ lat: ll.lat, lng: ll.lng }); } }}
        />
        <ClickToSet onChange={onChange} />
        <FollowPin value={value} />
      </MapContainer>
    </div>
  );
}
