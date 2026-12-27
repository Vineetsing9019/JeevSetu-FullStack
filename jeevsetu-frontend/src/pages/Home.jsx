// Home: one screen per role. User = report + my active SOS + help nearby. Admin = numbers + fake reports.
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, query } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { ACTIVE, STATUS, caseTitle, firstName } from '../meta';
import { LocationHeader } from '../shell';
import {
  AppBar, Body, Button, CaseRow, Empty, Icon, LoadError, Loading, MiniTrack, Row, Screen, SectionHead, TabBar, Thumb, useTitle,
} from '../ui';

export default function Home() {
  const { isAdmin } = useAuth();
  return isAdmin ? <AdminHome /> : <UserHome />;
}

const SHOW = 5;
const SHOW_TRACK = 2; // at most 2 "Your SOS / You're helping" cards, so the nearby list stays on screen

// Lists on Home are fetched again every 30 seconds while the tab is visible
function useEvery30s(load) {
  useEffect(() => {
    load();
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') load(true);
    }, 30000);
    return () => clearInterval(timer);
  }, [load]);
}

function UserHome() {
  useTitle('Home');
  const { user } = useAuth();
  const { viewer, radiusKm, setRadius, needsPlace } = useViewer();
  const nav = useNavigate();
  const [near, setNear] = useState(null);
  const [mine, setMine] = useState([]);
  const [helping, setHelping] = useState([]);
  const [error, setError] = useState('');

  // quiet = a background refresh: do not show the loading spinner again
  const asked = useRef(0);
  const load = useCallback(async (quiet) => {
    if (!quiet) setError('');
    const mine = ++asked.current;
    try {
      const [open, my, help] = await Promise.all([
        api('/cases' + query({ lat: viewer.lat, lng: viewer.lng, status: 'OPEN', radiusKm: radiusKm || undefined })),
        api('/cases/my'),
        api('/cases/helping'),
      ]);
      if (mine !== asked.current) return; // the place or radius changed meanwhile: this answer is old
      setNear(open.filter((c) => c.reporter?.id !== user.id)); // the server already leaves out my own SOS; this is just a safety net
      setMine(my.filter((c) => ACTIVE.includes(c.status) && !c.removed));
      setHelping(help.filter((c) => c.status === 'GOING' || c.status === 'AT_VET'));
    } catch (e) {
      if (!quiet && mine === asked.current) setError(e.message);
    }
  }, [viewer.lat, viewer.lng, radiusKm, user.id]);
  useEvery30s(load);

  // the SOS I am helping first, then my own SOS
  const tracks = [
    ...helping.map((c) => ({ key: 'h' + c.id, c, label: "You're helping" })),
    ...mine.map((c) => ({ key: 'm' + c.id, c, label: 'Your SOS' })),
  ];

  return (
    <Screen>
      <LocationHeader />
      <Body>
        <section className="hero-card">
          <div className="hero-top">
            <div>
              <h1>Saw a hurt animal?</h1>
              <p>Send an SOS in 1 minute. People near it will come to help.</p>
            </div>
            <span className="hero-emoji" aria-hidden="true">🐕</span>
          </div>
          <Button variant="sos" block onClick={() => nav('/report')}>🆘 Report an animal</Button>
        </section>

        {tracks.length > 0 && (
          <div className="track-list">
            {tracks.slice(0, SHOW_TRACK).map((t) => <TrackCard key={t.key} c={t.c} label={t.label} />)}
            {tracks.length > SHOW_TRACK && (
              <Link className="link track-more" to="/mine">See all {tracks.length} in My SOS</Link>
            )}
          </div>
        )}

        <SectionHead title="Need help near you" count={near && !needsPlace ? near.length : null}
          action={needsPlace ? null : <Link className="link" to="/nearby">See all</Link>} />
        {needsPlace && (
          <Empty emoji="📍" title="Where are you?" text="Tap “Choose your location” at the top, so we can show the animals that need help near you." />
        )}
        {!needsPlace && error && <LoadError message={error} onRetry={() => load()} />}
        {!needsPlace && !error && !near && <Loading kind="cases" rows={3} text="Finding SOS near you…" />}
        {!needsPlace && near && near.length > 0 && (
          <div className="list">{near.slice(0, SHOW).map((c) => <CaseRow key={c.id} c={c} />)}</div>
        )}
        {!needsPlace && near && near.length === 0 && (
          <Empty emoji="🎉" title="No SOS near you"
            text={radiusKm ? `No animal within ${radiusKm} km of ${viewer.name} needs help right now.` : 'No animal needs help right now.'}>
            {radiusKm > 0 && radiusKm < 50 && <Button variant="line" onClick={() => setRadius(50)}>Look up to 50 km</Button>}
          </Empty>
        )}
      </Body>
      <TabBar />
    </Screen>
  );
}

// "Track order" style card for an SOS you reported or are helping with.
function TrackCard({ c, label }) {
  const { user } = useAuth();
  const nav = useNavigate();
  const mineToHelp = c.helper?.id === user.id;
  let line = STATUS[c.status].label;
  if (c.status === 'OPEN') line = 'Waiting for a helper';
  if (c.status === 'GOING') {
    if (mineToHelp) line = c.reached ? 'You reached the spot' : 'You are going there';
    else line = `${firstName(c.helper?.name || 'Someone')} is going${c.reached ? ' · reached the spot' : ''}`;
  }
  if (c.status === 'AT_VET') line = 'At ' + (c.clinic?.name || c.clinicOther || 'a vet clinic');
  return (
    <button type="button" className="track-card" onClick={() => nav(`/case/${c.id}`)}>
      <Thumb c={c} size={52} round={12} />
      <span className="track-main">
        <small>{label} · {c.code}</small>
        <b>{caseTitle(c)}</b>
        <span className="track-line">{line}</span>
        <MiniTrack status={c.status} />
      </span>
      <Icon name="right" size={20} className="row-chev" />
    </button>
  );
}

function AdminHome() {
  useTitle('Admin');
  const [stats, setStats] = useState(null);
  const [flagged, setFlagged] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(async (quiet) => {
    if (!quiet) setError('');
    try {
      const [s, f] = await Promise.all([api('/admin/stats'), api('/admin/cases/flagged')]);
      setStats(s);
      setFlagged(f);
    } catch (e) {
      if (!quiet) setError(e.message);
    }
  }, []);
  useEvery30s(load);

  const boxes = stats ? [
    ['Need help', stats.needHelp, 'st-red'],
    ['Being helped', stats.beingHelped, 'st-amber'],
    ['Safe', stats.safe, 'st-green'],
    ['Users', stats.users, 'st-grey'],
  ] : [];

  return (
    <Screen>
      <AppBar title="Admin" sub="Check reports and manage the app" back={false} />
      <Body>
        {error && <LoadError message={error} onRetry={() => load()} />}
        {!error && !stats && <Loading kind="rows" />}
        {stats && (
          <>
            <div className="admin-stats">
              {boxes.map(([label, n, tone]) => (
                <div key={label} className={'admin-stat ' + tone}><b>{n}</b><span>{label}</span></div>
              ))}
            </div>

            <SectionHead title="Reported as fake" count={flagged.length}
              action={flagged.length > SHOW ? <Link className="link" to="/admin/flagged">See all</Link> : null} />
            {flagged.length ? (
              <div className="list">
                {flagged.slice(0, SHOW).map((c) => (
                  <CaseRow key={c.id} c={c} showStatus
                    extra={`⚑ Reported by ${c.flagCount} ${c.flagCount === 1 ? 'person' : 'people'}`} />
                ))}
              </div>
            ) : <p className="all-clear"><Icon name="check" size={18} /> Nothing to check</p>}

            <p className="group-label">Manage</p>
            <div className="group">
              <Row icon="flag" title="Fake reports" value={stats.flagged} to="/admin/flagged" />
              <Row icon="list" title="All SOS" sub={`${stats.removed} removed, ${stats.closed} closed`} to="/nearby" />
              <Row icon="users" title="Users" sub={`${stats.blockedUsers} blocked`} to="/admin/users" />
              <Row icon="clinic" title="Vet clinics" to="/admin/clinics" />
              <Row icon="phone" title="Helplines" to="/admin/helplines" />
            </div>
          </>
        )}
      </Body>
      <TabBar />
    </Screen>
  );
}
