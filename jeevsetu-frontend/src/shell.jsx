// App-wide pieces: "waking up" bar, location header, location and radius sheets, share link.
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BASE } from './api';
import { useAuth } from './auth';
import { useViewer } from './location';
import { usePulse } from './pulse';
import { PLACES, mapLink } from './geo';
import { URGENCY, animal, caseTitle, placeText } from './meta';
import { Icon, Pick, Sheet } from './ui';

// Yellow bar while a request is slow, usually because the free online server is waking up
// (api.js sends the "js-waking" event after 2.5 s). It does not block the page.
// A blue line while a saved copy is on screen and the real answer is still coming ("js-saved-copy" / "js-fresh").
export function WakingBar() {
  const [waking, setWaking] = useState(false);
  const [saved, setSaved] = useState(false);
  const [offline, setOffline] = useState(navigator.onLine === false);
  useEffect(() => {
    const goOffline = () => setOffline(true);
    const goOnline = () => setOffline(false);
    window.addEventListener('offline', goOffline);
    window.addEventListener('online', goOnline);
    return () => {
      window.removeEventListener('offline', goOffline);
      window.removeEventListener('online', goOnline);
    };
  }, []);
  useEffect(() => {
    const onWake = (e) => setWaking(e.detail);
    const onSaved = () => setSaved(true);
    const onFresh = () => setSaved(false);
    window.addEventListener('js-waking', onWake);
    window.addEventListener('js-saved-copy', onSaved);
    window.addEventListener('js-fresh', onFresh);
    return () => {
      window.removeEventListener('js-waking', onWake);
      window.removeEventListener('js-saved-copy', onSaved);
      window.removeEventListener('js-fresh', onFresh);
    };
  }, []);
  if (offline) return <div className="saved-copy" role="status">You are offline. Showing saved information.</div>;
  if (!waking && saved) return <div className="saved-copy" role="status">Showing a saved copy, updating…</div>;
  if (!waking) return null;
  return (
    <div className="waking" role="status">
      <span className="spinner-border spinner-border-sm" aria-hidden="true" />
      <span>Starting up, please wait. This can take up to 2 minutes the first time.</span>
    </div>
  );
}

// Home header: "📍 Thane station ▾" like food-delivery apps, and the bell on the right.
// needsPlace = a logged-in person who never chose a place (a new account): the sheet opens once by itself
// with the title "Where are you?", and the header says "Choose your location" instead of naming a place
// they are not at.
let askedOnce = false;
export function LocationHeader() {
  const { viewer, needsPlace } = useViewer();
  const { user } = useAuth();
  const { unseen } = usePulse();
  const nav = useNavigate();
  const [open, setOpen] = useState(false);
  useEffect(() => {
    if (needsPlace && !askedOnce) {
      askedOnce = true;
      setOpen(true);
    }
  }, [needsPlace]);
  let label = 'Your location';
  if (viewer.real) label = 'Live location';
  else if (viewer.last) label = 'Last location';
  return (
    <header className="loc-head">
      <button type="button" className="loc-btn" onClick={() => setOpen(true)}>
        <span className="loc-pin"><Icon name="pin" size={22} /></span>
        <span className="loc-text">
          <small>{needsPlace ? 'Where are you?' : label}</small>
          <b><span className="loc-name">{needsPlace ? 'Choose your location' : viewer.name}</span><Icon name="down" size={16} stroke={2.6} /></b>
        </span>
      </button>
      {user ? (
        <button type="button" className="bell" aria-label={`Notifications${unseen ? `, ${unseen} new` : ''}`} onClick={() => nav('/notifications')}>
          <Icon name="bell" size={22} />
          {unseen > 0 && <i className="bell-badge">{unseen > 9 ? '9+' : unseen}</i>}
        </button>
      ) : <span className="brand-mark" title="JeevSetu">🐾</span>}
      <LocationSheet open={open} onClose={() => setOpen(false)} />
    </header>
  );
}

// Choose where you are: live GPS, or one of the demo places
export function LocationSheet({ open, onClose }) {
  const { viewer, setViewer, goLive, needsPlace } = useViewer();
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');
  const pickLive = async () => {
    setBusy(true);
    setErr('');
    try {
      await goLive();
      onClose();
    } catch (e) {
      setErr(e.message + ' Pick a place from the list instead.');
    } finally {
      setBusy(false);
    }
  };
  return (
    <Sheet open={open} onClose={onClose} title={needsPlace ? 'Where are you?' : 'Choose your location'}>
      {needsPlace && <p className="sheet-text">So you see the animals that need help near you, and get an alert when a new SOS comes close.</p>}
      <Pick on={viewer.real} icon={<Icon name="locate" />} title={busy ? 'Finding you…' : 'Use my live location'}
        sub="Uses your phone's GPS" onClick={pickLive} />
      {err && <p className="form-error">{err}</p>}
      <p className="sheet-label">Or pick a place</p>
      {PLACES.map((p) => (
        <Pick key={p.id} on={!needsPlace && !viewer.real && viewer.name === p.name} icon={<Icon name="pin" size={20} />} title={p.name}
          onClick={() => { setViewer({ name: p.name, lat: p.lat, lng: p.lng, real: false }); onClose(); }} />
      ))}
    </Sheet>
  );
}

export const RADII = [2, 5, 10, 25, 50, 0];
export const radiusText = (r) => (r ? `${r} km` : 'Any distance');

export function RadiusSheet({ open, onClose }) {
  const { radiusKm, setRadius } = useViewer();
  return (
    <Sheet open={open} onClose={onClose} title="Show SOS within">
      {RADII.map((r) => (
        <Pick key={r} on={radiusKm === r} title={radiusText(r)}
          sub={r === 10 ? 'Best for most people' : undefined}
          onClick={() => { setRadius(r); onClose(); }} />
      ))}
    </Sheet>
  );
}

// Link to this SOS inside the app (works for people without an account too)
export const caseLink = (c) => window.location.origin + BASE + 'case/' + c.id;

// WhatsApp share text: what, how urgent, where, and the link
export function whatsappLink(c) {
  const text = [
    '🆘 Animal SOS on JeevSetu (' + c.code + ')',
    `${animal(c.animal).emoji} ${caseTitle(c)} (${URGENCY[c.urgency]?.label})`,
    `📍 ${placeText(c)}`,
    `Map: ${mapLink(c.latitude, c.longitude)}`,
    `Open the SOS: ${caseLink(c)}`,
    'Can you or a friend nearby help?',
  ].join('\n');
  return `https://wa.me/?text=${encodeURIComponent(text)}`;
}
