// Shared building blocks for every screen: layout, buttons, rows, sheets, tags.
// Rule for every screen: one job, one big main button.
import { createContext, useContext, useEffect, useId, useLayoutEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { NavLink, useNavigate, useNavigationType } from 'react-router-dom';
import { photoSrc } from './api';
import { useAuth } from './auth';
import { usePulse } from './pulse';
import { useViewer } from './location';
import { fmtKm, timeAgo } from './geo';
import { STATUS, TRACK, URGENCY, animal, caseTitle, initials, placeText } from './meta';

/* ---------- Icons (simple line icons) ---------- */
const PATHS = {
  home: <path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z" />,
  list: (<><rect x="5" y="4" width="14" height="17" rx="2" /><path d="M9 4V3h6v1M9 10h6M9 14h6M9 18h3" /></>),
  user: (<><circle cx="12" cy="8" r="4" /><path d="M4 21c0-4 3.6-6 8-6s8 2 8 6" /></>),
  back: <path d="M15 18l-6-6 6-6" />,
  right: <path d="M9 6l6 6-6 6" />,
  down: <path d="M6 9l6 6 6-6" />,
  close: <path d="M6 6l12 12M18 6 6 18" />,
  more: (<><circle cx="5" cy="12" r="1.7" fill="currentColor" stroke="none" /><circle cx="12" cy="12" r="1.7" fill="currentColor" stroke="none" /><circle cx="19" cy="12" r="1.7" fill="currentColor" stroke="none" /></>),
  pin: (<><path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z" /><circle cx="12" cy="9.5" r="2.5" /></>),
  share: (<><circle cx="18" cy="5" r="3" /><circle cx="6" cy="12" r="3" /><circle cx="18" cy="19" r="3" /><path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4" /></>),
  camera: (<><path d="M4 8h3l2-3h6l2 3h3a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z" /><circle cx="12" cy="13.5" r="3.5" /></>),
  check: <path d="M5 12.5l4.5 4.5L19 7.5" />,
  map: <path d="M9 4 3 6v14l6-2 6 2 6-2V4l-6 2-6-2zM9 4v14M15 6v14" />,
  nav: <path d="M3 11l18-8-8 18-2-8-8-2z" />,
  shield: (<><path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z" /><path d="M8.5 12l2.5 2.5 4.5-5" /></>),
  chat: <path d="M20 12a8 8 0 0 1-11.8 7L4 20l1.1-4A8 8 0 1 1 20 12z" />,
  // the one WhatsApp icon: a speech bubble with a phone receiver in it
  whatsapp: (<><path d="M20.5 12a8.5 8.5 0 0 1-12.6 7.4L3.5 20.5l1.1-4.3A8.5 8.5 0 1 1 20.5 12z" /><path d="M9.3 8.7c-.7 1.1 0 3.1 1.6 4.6s3.6 2.2 4.6 1.5" /></>),
  plus: <path d="M12 5v14M5 12h14" />,
  help: (<><circle cx="12" cy="12" r="9" /><path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .8-1 1.5V14M12 17.5v.01" /></>),
  logout: <path d="M15 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4M10 17l5-5-5-5M15 12H3" />,
  clinic: (<><rect x="4" y="4" width="16" height="16" rx="3" /><path d="M12 8v8M8 12h8" /></>),
  target: (<><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="4" /></>),
  flag: <path d="M5 21V4h12l-2 4 2 4H5" />,
  trash: <path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" />,
  edit: <path d="M4 20h4l10-10-4-4L4 16v4zM13 7l4 4" />,
  locate: (<><circle cx="12" cy="12" r="3" /><circle cx="12" cy="12" r="7" /><path d="M12 2v3M12 19v3M2 12h3M19 12h3" /></>),
  stop: (<><circle cx="12" cy="12" r="9" /><path d="M8 12h8" /></>),
  phone: <path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2" />,
  bell: (<><path d="M6 17V11a6 6 0 0 1 12 0v6l2 2H4z" /><path d="M10 21h4" /></>),
  lock: (<><rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></>),
  users: (<><circle cx="9" cy="8" r="3.5" /><path d="M2 20c0-3.5 3-5.5 7-5.5s7 2 7 5.5" /><circle cx="17" cy="9" r="2.5" /><path d="M17 14.5c3 0 5 1.7 5 4.5" /></>),
  radar: (<><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><path d="M12 12l6-6" /></>),
  restore: <path d="M4 11a8 8 0 1 1 2.3 5.7M4 5v6h6" />,
  swap: <path d="M4 8h13l-3-3M20 16H7l3 3" />,
  expand: <path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5" />,
  eye: (<><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z" /><circle cx="12" cy="12" r="3" /></>),
  sort: <path d="M7 4v16M7 20l-3-3M7 20l3-3M17 20V4M17 4l-3 3M17 4l3 3" />,
};

export function Icon({ name, size = 22, stroke = 2, className = '' }) {
  return (
    <svg className={`ic ${className}`} width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth={stroke} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {PATHS[name]}
    </svg>
  );
}

/* ---------- Layer: sheets and banners open inside the phone frame ---------- */
export const LayerCtx = createContext(null);
export function Layer({ children }) {
  const el = useContext(LayerCtx);
  return el ? createPortal(children, el) : null;
}

/* ---------- What every pop-up shares (bottom sheet, camera, full-screen photo) ----------
   useLayer(open, onClose) gives the pop-up a ref for its outer element and does four things:
   1. the phone's Back button closes the pop-up instead of leaving the page (one history step per pop-up),
   2. Esc closes it (only the top one),
   3. the keyboard focus moves into it and cannot reach the page behind (that page is made "inert"),
   4. when it closes, the focus goes back to the button that opened it. */
const LOAD = Math.random().toString(36).slice(2, 7); // new on every page load, so an old history step is never taken for a live pop-up
const layers = [];         // the open pop-ups, the top one last
const closing = new Set(); // pop-ups that closed in this very moment (one that swaps for another hands over its history step)

function setInert() {
  document.querySelectorAll('.app-root > .screen').forEach((el) => { el.inert = layers.length > 0; });
  layers.forEach((l, i) => { if (l.ref.current) l.ref.current.inert = i < layers.length - 1; });
}
if (typeof window !== 'undefined') {
  // Back landed on the history step of a pop-up that is no longer open (the page moved on while it was open): skip it
  window.addEventListener('popstate', () => {
    const top = window.history.state?.jsLayer;
    if (top && !layers.some((l) => l.id === top)) window.history.back();
  });
}

export function useLayer(open, onClose) {
  const ref = useRef(null);
  const id = LOAD + useId();
  const close = useRef(onClose);
  useEffect(() => { close.current = onClose; });
  useEffect(() => {
    if (!open) return undefined;
    const me = { id, ref };
    const before = document.activeElement;
    layers.push(me);
    setInert();
    const state = window.history.state || {};
    if (closing.has(id)) closing.delete(id); // opened again in the same moment: its step is still there
    else if (state.jsLayer && closing.has(state.jsLayer)) window.history.replaceState({ ...state, jsLayer: id }, '');
    else window.history.pushState({ ...state, jsLayer: id }, '');

    const onPop = () => {
      const top = window.history.state?.jsLayer;
      const above = layers.slice(layers.indexOf(me)).some((l) => l.id === top);
      if (!above) close.current(); // Back went past this pop-up's step
    };
    const onKey = (e) => {
      if (e.key === 'Escape' && layers[layers.length - 1] === me) close.current();
    };
    window.addEventListener('popstate', onPop);
    window.addEventListener('keydown', onKey);
    const el = ref.current;
    if (el && !el.contains(document.activeElement)) el.focus({ preventScroll: true });

    return () => {
      window.removeEventListener('popstate', onPop);
      window.removeEventListener('keydown', onKey);
      layers.splice(layers.indexOf(me), 1);
      setInert();
      if (before && before.focus && document.contains(before)) before.focus({ preventScroll: true });
      // closed by X, a button or a tap outside: take its step out of the history again
      closing.add(id);
      setTimeout(() => {
        if (!closing.delete(id)) return;
        if (window.history.state?.jsLayer === id) window.history.back();
      }, 0);
    };
  }, [open, id]);
  return ref;
}

// Run fn once no pop-up's history step is on top any more (e.g. "Discard" in a sheet, then leave the page)
export function whenLayersClosed(fn) {
  const go = () => {
    if (window.history.state?.jsLayer) window.addEventListener('popstate', go, { once: true });
    else fn();
  };
  setTimeout(go, 0);
}

/* ---------- Page title in the browser tab ---------- */
export function useTitle(title) {
  useEffect(() => {
    document.title = title ? `${title} · JeevSetu` : 'JeevSetu · Animal SOS';
  }, [title]);
}

/* ---------- Page layout ---------- */
export const Screen = ({ children, className = '' }) => <div className={`screen ${className}`}>{children}</div>;
export const Body = ({ children, className = '', ref }) => <main ref={ref} className={`body ${className}`}>{children}</main>;

// A list page keeps its place: const ref = useKeepScroll('nearby|SAFE', listIsOnScreen); <Body ref={ref}>
// Coming Back to the page scrolls to where it was left; opening it fresh (a tab, a link) starts at the top.
const scrolls = new Map();
export function useKeepScroll(key, ready) {
  const ref = useRef(null);
  const cameBack = useNavigationType() === 'POP';
  const placed = useRef('');
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || !ready) return undefined;
    if (placed.current !== key) {
      // once per list: back where it was, or at the top for another tab or filter
      el.scrollTop = cameBack && placed.current === '' ? scrolls.get(key) || 0 : 0;
      placed.current = key;
    }
    const onScroll = () => scrolls.set(key, el.scrollTop);
    el.addEventListener('scroll', onScroll, { passive: true });
    return () => el.removeEventListener('scroll', onScroll);
  }, [key, ready, cameBack]);
  return ref;
}
export const Foot = ({ children }) => <footer className="foot">{children}</footer>;

export function AppBar({ title, sub, back = true, onBack, right }) {
  const nav = useNavigate();
  const goBack = onBack || (() => (window.history.state?.idx > 0 ? nav(-1) : nav('/')));
  return (
    <header className="appbar">
      {back ? (
        <button type="button" className="icon-btn" aria-label="Back" onClick={goBack}><Icon name="back" size={24} /></button>
      ) : <span className="appbar-gap" />}
      <div className="appbar-title">
        <h1>{title}</h1>
        {sub && <small>{sub}</small>}
      </div>
      <div className="appbar-right">{right}</div>
    </header>
  );
}

// The round ⋯ button at the top right that opens the extra options
export const MoreButton = ({ onClick }) => (
  <button type="button" className="icon-btn" aria-label="More options" onClick={onClick}><Icon name="more" /></button>
);

/* ---------- Buttons ---------- */
// variant: primary (filled) | sos (filled red, only for sending an SOS) | line (outlined) | text | danger (outlined red)
export function Button({ variant = 'primary', size, block, icon, busy, children, className = '', type = 'button', disabled, ...rest }) {
  const cls = `b b-${variant}${size === 'sm' ? ' b-sm' : ''}${block ? ' b-block' : ''} ${className}`;
  return (
    <button type={type} className={cls} disabled={disabled || busy} {...rest}>
      {busy ? <span className="spinner-border spinner-border-sm" aria-hidden="true" /> : icon && <Icon name={icon} size={size === 'sm' ? 18 : 20} />}
      {children}
    </button>
  );
}
// Same look, but opens an outside link (WhatsApp, Google Maps, phone call).
export function LinkButton({ variant = 'line', size, block, icon, href, children, className = '' }) {
  const outside = href.startsWith('http');
  return (
    <a className={`b b-${variant}${size === 'sm' ? ' b-sm' : ''}${block ? ' b-block' : ''} ${className}`} href={href}
      target={outside ? '_blank' : undefined} rel={outside ? 'noopener noreferrer' : undefined}>
      {icon && <Icon name={icon} size={size === 'sm' ? 18 : 20} />}
      {children}
    </a>
  );
}
// Every WhatsApp button in the app: outlined (never the main button), the same icon, 44 px high, opens in a
// new tab (the WhatsApp app on a phone, WhatsApp Web on a computer). The links are built in whatsapp.js.
// No href (not a mobile number, a closed SOS, no admin number) = no button. No children = an icon-only button.
export function WaButton({ href, size, block, label, children, className = '', onClick }) {
  if (!href) return null;
  const cls = `b b-line b-wa${size === 'sm' ? ' b-sm' : ''}${block ? ' b-block' : ''}${children ? '' : ' b-wa-icon'} ${className}`;
  return (
    <a className={cls} href={href} target="_blank" rel="noopener noreferrer" aria-label={label} onClick={onClick}>
      <Icon name="whatsapp" size={size === 'sm' && children ? 18 : 20} />
      {children}
    </a>
  );
}

/* ---------- Bottom tabs ---------- */
const TABS = {
  USER: [['/', 'Home', 'home'], ['/mine', 'My SOS', 'list'], ['/nearby', 'Nearby', 'radar'], ['/profile', 'Profile', 'user']],
  ADMIN: [['/', 'Home', 'home'], ['/nearby', 'All SOS', 'list'], ['/profile', 'Profile', 'user']],
};
export function TabBar() {
  const { user } = useAuth();
  const { openNear } = usePulse();
  if (!user) return null;
  return (
    <nav className="tabbar" aria-label="Main">
      {TABS[user.role === 'ADMIN' ? 'ADMIN' : 'USER'].map(([to, label, icon]) => (
        <NavLink key={to} to={to} end className={({ isActive }) => `tab${isActive ? ' active' : ''}`}>
          <span className="tab-icon">
            <Icon name={icon} size={24} />
            {to === '/nearby' && user.role !== 'ADMIN' && openNear > 0 && <i className="tab-badge">{openNear > 99 ? '99+' : openNear}</i>}
          </span>
          <span>{label}</span>
        </NavLink>
      ))}
    </nav>
  );
}

/* ---------- Bottom sheet (pop-up from the bottom, like every phone app) ---------- */
// sticky = a sheet with something typed in it: a tap on the dark area does not close it (X and Back do)
export function Sheet({ open, onClose, title, children, foot, sticky = false }) {
  const ref = useLayer(open, onClose);
  if (!open) return null;
  return (
    <Layer>
      <div className="sheet-wrap" role="dialog" aria-modal="true" aria-label={title} ref={ref} tabIndex={-1}>
        <div className="sheet-dim" onClick={sticky ? undefined : onClose} />
        <div className="sheet">
          <div className="sheet-grab" />
          <div className="sheet-head">
            <h2>{title}</h2>
            <button type="button" className="icon-btn" aria-label="Close" onClick={onClose}><Icon name="close" /></button>
          </div>
          <div className="sheet-body">{children}</div>
          {foot && <div className="sheet-foot">{foot}</div>}
        </div>
      </div>
    </Layer>
  );
}

/* ---------- Tags (colour = meaning) ---------- */
const URG_TONE = { EMERGENCY: 'red', HELP: 'amber' };
const STATUS_TONE = { OPEN: 'red', GOING: 'amber', AT_VET: 'blue', SAFE: 'green', CLOSED: 'grey' };
export const Tag = ({ tone = 'grey', children }) => <span className={`tag tag-${tone}`}>{children}</span>;
export const UrgencyTag = ({ urgency }) => (urgency ? <Tag tone={URG_TONE[urgency]}>{URGENCY[urgency].label}</Tag> : null);
export const StatusTag = ({ status }) => <Tag tone={STATUS_TONE[status]}>{STATUS[status]?.label || status}</Tag>;
export const DemoTag = () => <span className="demo-tag">Demo</span>;

/* ---------- Photos from the API ---------- */
// The photo of an SOS the admin removed is only for its reporter and the admin, so the server wants
// the login token. A plain <img src> cannot send it, so for such a photo (locked = true) we download it
// with the token and show it from the browser's memory (a "blob:" link). Other photos are plain links.
export function usePhotoSrc(photoUrl, locked) {
  const [blobUrl, setBlobUrl] = useState(null);
  useEffect(() => {
    if (!locked || !photoUrl) return undefined;
    let url = null;
    let gone = false;
    fetch(photoSrc(photoUrl), { headers: { Authorization: 'Bearer ' + localStorage.getItem('token') } })
      .then((r) => (r.ok ? r.blob() : null))
      .then((b) => {
        if (b && !gone) {
          url = URL.createObjectURL(b);
          setBlobUrl(url);
        }
      })
      .catch(() => {});
    // free the memory when the page closes
    return () => {
      gone = true;
      if (url) URL.revokeObjectURL(url);
    };
  }, [photoUrl, locked]);
  if (!photoUrl) return null;
  return locked ? blobUrl : photoSrc(photoUrl);
}

/* ---------- Animal picture (photo, or a coloured tile with the animal) ---------- */
// src = a photo that is not uploaded yet (the report form); otherwise the case's photoUrl from the API
export function Thumb({ c, src, size = 64, round = 14 }) {
  const a = animal(c.animal);
  const style = { width: size, height: size, borderRadius: round };
  // lists ask for the small picture (?size=thumb). A server that does not know it yet sends the full photo.
  const small = c.photoUrl && c.photoUrl.startsWith('/api/photos/') && !c.photoUrl.includes('?') ? c.photoUrl + '?size=thumb' : c.photoUrl;
  const remote = usePhotoSrc(src ? null : small, !!c.removed);
  const photo = src || remote;
  if (photo) return <img className="thumb" src={photo} alt={a.label} style={style} loading="lazy" />;
  return (
    <span className="thumb" style={{ ...style, background: `linear-gradient(135deg, ${a.bg[0]}, ${a.bg[1]})`, fontSize: Math.round(size * 0.5) }}>
      {a.emoji}
    </span>
  );
}

// Big photo on the SOS page. Wide photos fill the frame. Tall phone photos are shown whole
// (so the animal is never cut off) on a soft blurred copy of the same photo instead of empty bars.
export function CasePhoto({ c, height = 230 }) {
  const [tall, setTall] = useState(false);
  const [big, setBig] = useState(false);
  const a = animal(c.animal);
  const src = usePhotoSrc(c.photoUrl, !!c.removed);
  if (!src) {
    return (
      <div className="hero" style={{ height }}>
        <div className="hero-art" style={{ background: `linear-gradient(135deg, ${a.bg[0]}, ${a.bg[1]})` }}>
          <span>{a.emoji}</span>
          {!c.photoUrl && <small>No photo</small>}
        </div>
      </div>
    );
  }
  const measure = (e) => setTall(e.currentTarget.naturalHeight > e.currentTarget.naturalWidth * 1.1);
  return (
    <div className={`hero case-photo${tall ? ' tall' : ''}`} style={{ height, '--photo': `url("${src}")` }}>
      <button type="button" className="photo-open" aria-label="Open the photo full screen" onClick={() => setBig(true)}>
        <img src={src} alt={a.label} onLoad={measure} />
        <span className="photo-zoom" aria-hidden="true"><Icon name="expand" size={16} /></span>
      </button>
      <PhotoViewer open={big} src={src} alt={a.label} onClose={() => setBig(false)} />
    </div>
  );
}

/* ---------- A photo on the whole screen ---------- */
// Pinch with two fingers (or the mouse wheel) to zoom, drag to move, tap twice to zoom in and out.
// X, Esc and the phone's Back button close it (useLayer).
export function PhotoViewer({ open, src, alt = '', onClose }) {
  const ref = useLayer(open, onClose);
  const [zoom, setZoom] = useState(1);
  const fingers = useRef(new Map());
  const pinch = useRef(null); // { dist, zoom } when the second finger came down
  const lastTap = useRef(0);
  useEffect(() => { if (open) setZoom(1); }, [open]);
  if (!open) return null;
  const clamp = (z) => Math.min(4, Math.max(1, z));
  const spread = () => {
    const [a, b] = [...fingers.current.values()];
    return Math.hypot(a.x - b.x, a.y - b.y);
  };
  const down = (e) => {
    fingers.current.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (fingers.current.size === 2) pinch.current = { dist: spread(), zoom };
  };
  const move = (e) => {
    if (!fingers.current.has(e.pointerId)) return;
    fingers.current.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (fingers.current.size === 2 && pinch.current) setZoom(clamp(pinch.current.zoom * (spread() / pinch.current.dist)));
  };
  const up = (e) => {
    fingers.current.delete(e.pointerId);
    if (fingers.current.size < 2) pinch.current = null;
  };
  const tap = () => {
    const now = Date.now();
    if (now - lastTap.current < 320) setZoom(zoom > 1 ? 1 : 2.5);
    lastTap.current = now;
  };
  return (
    <Layer>
      <div className="viewer" role="dialog" aria-modal="true" aria-label="Photo" ref={ref} tabIndex={-1}>
        <div className={`viewer-pan${zoom > 1 ? ' zoomed' : ''}`} onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerCancel={up}
          onWheel={(e) => setZoom(clamp(zoom * (e.deltaY < 0 ? 1.15 : 0.87)))} onClick={tap}>
          <img src={src} alt={alt} draggable={false} style={{ width: `${zoom * 100}%`, maxHeight: zoom > 1 ? 'none' : '100%' }} />
        </div>
        <button type="button" className="viewer-x" aria-label="Close photo" onClick={onClose}><Icon name="close" /></button>
        <p className="viewer-tip" aria-hidden="true">{zoom > 1 ? 'Drag to move · tap twice to fit' : 'Pinch or tap twice to zoom'}</p>
      </div>
    </Layer>
  );
}

/* ---------- One SOS in a list ---------- */
// "since 12 min", or "just now"
const since = (time) => (timeAgo(time) === 'just now' ? 'just now' : 'since ' + timeAgo(time).replace(' ago', ''));
// calm = the extra line is a next step, not a warning (grey-green instead of red)
export function CaseRow({ c, showStatus = false, extra, calm = false }) {
  const nav = useNavigate();
  const { user } = useAuth();
  // while someone is going: who, and since when ("You are going · 12 min ago"), fresher than the report time
  let when = timeAgo(c.createdAt);
  if (showStatus && c.status === 'GOING' && c.goingAt) {
    const mine = user && c.helper?.id === user.id;
    when = c.reached
      ? `${mine ? 'You reached' : 'Reached'} ${timeAgo(c.reachedAt || c.goingAt)}`
      : `${mine ? 'You are going' : 'Going'} · ${since(c.goingAt)}`;
  }
  if (showStatus && c.status === 'AT_VET' && c.atVetAt) when = `At the vet · ${since(c.atVetAt)}`;
  const { knowsPlace } = useViewer(); // no "2 km" from a place the person never chose
  const tag = showStatus && c.status !== 'OPEN' ? <StatusTag status={c.status} /> : <UrgencyTag urgency={c.urgency} />;
  return (
    <button type="button" className="case-row" onClick={() => nav(`/case/${c.id}`)}>
      <Thumb c={c} />
      <span className="case-row-main">
        <b className="case-row-title">{caseTitle(c)}</b>
        <span className="case-row-meta">
          {c.removed ? <Tag tone="grey">Removed</Tag> : tag}
          <span className="case-row-when">{knowsPlace && c.distanceKm != null ? `${fmtKm(c.distanceKm)} · ` : ''}{when}</span>
          {c.demo && <DemoTag />}
        </span>
        <span className="case-row-place">{placeText(c)}</span>
        {extra && <span className={`case-row-extra${calm ? ' calm' : ''}`}>{extra}</span>}
      </span>
      <Icon name="right" size={18} className="row-chev" />
    </button>
  );
}

/* ---------- Progress, like an order tracker ---------- */
export function Tracker({ status }) {
  const idx = TRACK.findIndex((t) => t.status === status);
  return (
    <ol className="tracker">
      {TRACK.map((t, i) => {
        const state = i < idx || status === 'SAFE' ? 'done' : i === idx ? 'now' : 'todo';
        return (
          <li key={t.status} className={`trk ${state}`}>
            <span className="trk-dot">{state === 'done' && <Icon name="check" size={13} stroke={3.2} />}</span>
            <span className="trk-label">{t.label}</span>
          </li>
        );
      })}
    </ol>
  );
}
export function MiniTrack({ status }) {
  const idx = TRACK.findIndex((t) => t.status === status);
  return <span className="mini-track">{TRACK.map((t, i) => <i key={t.status} className={i <= idx ? 'on' : ''} />)}</span>;
}

/* ---------- Lists and rows ---------- */
// A row that opens and closes (named Fold, because Bootstrap already uses the word "collapse")
export function Fold({ icon, title, sub, children, open: startOpen = false }) {
  const [open, setOpen] = useState(startOpen);
  return (
    <section className={`fold${open ? ' open' : ''}`}>
      <button type="button" className="lrow" aria-expanded={open} onClick={() => setOpen(!open)}>
        {icon && <span className="row-icon">{icon}</span>}
        <span className="row-main"><b>{title}</b>{sub && <small>{sub}</small>}</span>
        <Icon name="down" size={20} className="row-chev fold-chev" />
      </button>
      {open && <div className="fold-body">{children}</div>}
    </section>
  );
}

export function Row({ icon, title, sub, value, onClick, to, href, danger, chevron = true }) {
  const nav = useNavigate();
  const inner = (
    <>
      {icon && <span className={`row-icon${danger ? ' danger' : ''}`}>{typeof icon === 'string' && PATHS[icon] ? <Icon name={icon} /> : icon}</span>}
      <span className="row-main"><b className={danger ? 'danger' : ''}>{title}</b>{sub && <small>{sub}</small>}</span>
      {value != null && value !== '' && <span className="row-value">{value}</span>}
      {chevron && <Icon name="right" size={18} className="row-chev" />}
    </>
  );
  if (href) {
    const outside = href.startsWith('http');
    return <a className="lrow" href={href} target={outside ? '_blank' : undefined} rel={outside ? 'noopener noreferrer' : undefined} onClick={onClick}>{inner}</a>;
  }
  return <button type="button" className="lrow" onClick={onClick || (to ? () => nav(to) : undefined)}>{inner}</button>;
}

export function Pick({ on, onClick, icon, title, sub }) {
  return (
    <button type="button" className={`pick${on ? ' on' : ''}`} onClick={onClick} aria-pressed={on}>
      {icon && <span className="pick-icon">{icon}</span>}
      <span className="pick-main"><b>{title}</b>{sub && <small>{sub}</small>}</span>
      <span className="radio" />
    </button>
  );
}

export const SectionHead = ({ title, count, action }) => (
  <div className="section-head">
    <h2>{title}{count != null && <span className="count">{count}</span>}</h2>
    {action}
  </div>
);

export const Empty = ({ emoji, title, text, children }) => (
  <div className="empty">
    <div className="empty-emoji">{emoji}</div>
    <h3>{title}</h3>
    {text && <p>{text}</p>}
    {children}
  </div>
);

// While a page waits for the server.
// kind = the shape of what is coming, drawn as soft grey blocks ("skeleton") in the same place and size,
// so nothing jumps when the data arrives: "cases" (rows with a picture), "rows" (plain rows), "case" (one SOS
// or clinic page). Without kind: a small spinner with the text.
export function Loading({ text = 'Loading…', kind, rows = 5 }) {
  const said = <span className="visually-hidden">{text}</span>;
  if (kind === 'cases' || kind === 'rows') {
    return (
      <div className={`list top sk-list${kind === 'rows' ? ' plain' : ''}`} role="status">
        {said}
        {Array.from({ length: rows }, (_, i) => (
          <div key={i} className="sk-row" aria-hidden="true">
            <span className="sk sk-thumb" />
            <span className="sk-lines"><i className="sk w60" /><i className="sk w40" />{kind === 'cases' && <i className="sk w80" />}</span>
          </div>
        ))}
      </div>
    );
  }
  if (kind === 'case') {
    return (
      <div role="status">
        {said}
        <div aria-hidden="true">
          <div className="sk sk-hero" />
          <div className="case-head"><span className="sk-lines"><i className="sk sk-title w60" /><i className="sk w40" /></span></div>
          <div className="box"><span className="sk-lines"><i className="sk w80" /><i className="sk w60" /></span></div>
          <div className="box"><span className="sk-lines"><i className="sk w40" /></span><div className="sk sk-map" /></div>
        </div>
      </div>
    );
  }
  return (
    <div className="empty" role="status">
      <div className="spinner-border text-secondary mb-2" aria-hidden="true" />
      <p>{text}</p>
    </div>
  );
}

// When loading failed: the message and one "Try again" button
export const LoadError = ({ message, onRetry }) => (
  <Empty emoji="📡" title="Could not load" text={message}>
    <Button variant="line" icon="restore" onClick={onRetry}>Try again</Button>
  </Empty>
);

export const Avatar = ({ name, size = 40 }) => (
  <span className="avatar" style={{ width: size, height: size, fontSize: Math.round(size * 0.38) }}>{initials(name)}</span>
);

// A form field: label on top, the error (or a hint) under the box
export function Field({ label, error, hint, children }) {
  return (
    <label className="field">
      <span className="field-label">{label}</span>
      {children}
      {error ? <span className="field-error">{error}</span> : hint ? <span className="field-hint">{hint}</span> : null}
    </label>
  );
}

export function Segments({ value, onChange, options }) {
  return (
    <div className={'segments' + (options.length > 3 ? ' scrolls' : '')} role="tablist">
      {options.map((o) => (
        <button key={o.value} type="button" role="tab" aria-selected={value === o.value}
          className={`seg${value === o.value ? ' on' : ''}`} onClick={() => onChange(o.value)}>
          {o.label}
          {o.count != null && <span className="seg-count">{o.count}</span>}
        </button>
      ))}
    </div>
  );
}

/* ---------- Everything that happened on one SOS (oldest first) ---------- */
// locked = the SOS was removed by the admin (its photos need the login token)
function TimelinePhoto({ url, locked }) {
  const src = usePhotoSrc(url, locked);
  const [big, setBig] = useState(false);
  if (!src) return null;
  return (
    <>
      <button type="button" className="photo-open tl-photo-btn" aria-label="Open the photo full screen" onClick={() => setBig(true)}>
        <img src={src} alt="Photo with this update" className="tl-photo" loading="lazy" />
      </button>
      <PhotoViewer open={big} src={src} alt="Photo with this update" onClose={() => setBig(false)} />
    </>
  );
}

// canDelete(u) says which updates show "Delete" (the person who wrote it, or the admin); onDelete(u) asks first
// shareLink(u) gives the WhatsApp link for a written update (nothing = no "Share" link on that row)
export function Timeline({ updates, locked = false, canDelete, onDelete, shareLink }) {
  const { user } = useAuth();
  return (
    <ul className="timeline">
      {updates.map((u) => (
        <li key={u.id} className={u.type === 'STATUS' ? 'status' : ''}>
          <span className="tl-dot" />
          <div className="tl-body">
            <div className="tl-head">
              <b>{u.user && user && u.user.id === user.id ? 'You' : u.user?.name || 'JeevSetu'}</b>
              {u.type === 'STATUS' && <span className="tl-kind">Status</span>}
              <small>{timeAgo(u.createdAt)}</small>
            </div>
            <p>{u.text}</p>
            {u.photoUrl && <TimelinePhoto url={u.photoUrl} locked={locked} />}
            {(shareLink?.(u) || canDelete?.(u)) && (
              <span className="tl-actions">
                {shareLink?.(u) && (
                  <a className="link-btn tl-del tl-share" href={shareLink(u)} target="_blank" rel="noopener noreferrer">
                    <Icon name="whatsapp" size={16} /> Share on WhatsApp
                  </a>
                )}
                {canDelete?.(u) && <button type="button" className="link-btn tl-del" onClick={() => onDelete(u)}>Delete</button>}
              </span>
            )}
          </div>
        </li>
      ))}
    </ul>
  );
}
