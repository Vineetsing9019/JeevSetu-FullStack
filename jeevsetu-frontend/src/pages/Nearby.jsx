// SOS near you as a list or on a map (?view=map). For the admin: every SOS, also closed and removed ones.
// A user sees other people's SOS here (the server leaves out their own; those are on Home and in My SOS),
// so "Need help" here, the Nearby tab badge and "Need help near you" on Home are the same number.
// User: GET /api/cases?lat&lng&status=ALL&radiusKm   Admin: GET /api/admin/cases
// The chosen tab, sort order and animal are kept in the address (?tab=SAFE&sort=near&animal=DOG), and the
// list and the scroll position are remembered, so coming Back from an SOS shows the list as it was left.
import { useCallback, useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { apiAll, query, recall, remember } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { RadiusSheet, radiusText } from '../shell';
import { CaseMap } from '../map';
import { ANIMALS, animal as animalOf, firstName } from '../meta';
import { AppBar, Body, Button, CaseRow, Empty, Icon, LoadError, Loading, Pick, Screen, Segments, Sheet, TabBar, useKeepScroll, useTitle, whenLayersClosed } from '../ui';

const TABS = ['OPEN', 'HELPED', 'SAFE', 'CLOSED', 'REMOVED'];
// how the list can be ordered (the admin's list has no distance, so no "Nearest first" there)
const SORTS = [
  { id: 'urgent', label: 'Urgent first', sub: 'Emergencies on top, then the nearest' },
  { id: 'near', label: 'Nearest first', sub: 'The closest animal on top' },
  { id: 'new', label: 'Newest first', sub: 'The latest SOS on top' },
];
const far = (c) => (c.distanceKm == null ? Infinity : c.distanceKm);
const newest = (a, b) => new Date(b.createdAt) - new Date(a.createdAt);
const ORDER = {
  urgent: (a, b) => (a.urgency === b.urgency ? far(a) - far(b) || newest(a, b) : a.urgency === 'EMERGENCY' ? -1 : 1),
  near: (a, b) => far(a) - far(b) || newest(a, b),
  new: newest,
};

export default function Nearby() {
  const { isAdmin } = useAuth();
  useTitle(isAdmin ? 'All SOS' : 'SOS near you');
  const { viewer, radiusKm, setRadius, knowsPlace } = useViewer();
  const [params, setParams] = useSearchParams();
  const view = params.get('view') === 'map' ? 'map' : 'list';
  const tab = TABS.includes(params.get('tab')) ? params.get('tab') : 'OPEN';
  const sort = ORDER[params.get('sort')] && !(isAdmin && params.get('sort') === 'near') ? params.get('sort') : 'urgent';
  const animal = ANIMALS.some((a) => a.id === params.get('animal')) ? params.get('animal') : '';
  const reporter = isAdmin ? Number(params.get('reporter')) || 0 : 0; // admin: only the SOS of one person (from Users)
  // change one or more of them; the address is replaced, not added to, so Back still leaves the page
  const set = (change) => {
    const next = new URLSearchParams(window.location.search);
    Object.keys(change).forEach((k) => (change[k] ? next.set(k, change[k]) : next.delete(k)));
    setParams(next, { replace: true });
  };

  // a choice made in a sheet: the sheet closes first (its Back step goes), then the address changes
  const pick = (change) => {
    setSheet(null);
    whenLayersClosed(() => set(change));
  };

  const key = `nearby|${isAdmin}|${viewer.lat}|${viewer.lng}|${radiusKm}`;
  const [all, setAll] = useState(() => recall(key) || null);
  const [error, setError] = useState('');
  const [sheet, setSheet] = useState(null); // 'radius' | 'sort' | 'animal'
  const asked = useRef(0);

  const load = useCallback(async () => {
    setError('');
    const mine = ++asked.current;
    try {
      const list = isAdmin
        ? await apiAll('/admin/cases' + query({ status: 'ALL' }))
        : await apiAll('/cases' + query({ lat: viewer.lat, lng: viewer.lng, status: 'ALL', radiusKm: radiusKm || undefined }));
      if (mine !== asked.current) return; // a newer question (another radius or place) was asked meanwhile: drop this late answer
      remember(key, list);
      setAll(list);
    } catch (e) {
      if (mine === asked.current) setError(e.message);
    }
  }, [isAdmin, viewer.lat, viewer.lng, radiusKm, key]);
  useEffect(() => { load(); }, [load]);

  // the segments: Need help / Being helped / Safe (+ Closed and Removed for the admin). The counts follow the animal filter.
  const wanted = (all || []).filter((c) => (!animal || c.animal === animal) && (!reporter || c.reporter?.id === reporter));
  const live = wanted.filter((c) => !c.removed);
  const groups = {
    OPEN: live.filter((c) => c.status === 'OPEN'),
    HELPED: live.filter((c) => c.status === 'GOING' || c.status === 'AT_VET'),
    SAFE: live.filter((c) => c.status === 'SAFE'),
    CLOSED: live.filter((c) => c.status === 'CLOSED'),
    REMOVED: wanted.filter((c) => c.removed),
  };
  const options = [
    { value: 'OPEN', label: 'Need help', count: all ? groups.OPEN.length : null },
    { value: 'HELPED', label: 'Helping', count: all ? groups.HELPED.length : null }, // someone is going, or it is at the vet
    { value: 'SAFE', label: 'Safe', count: all ? groups.SAFE.length : null },
    ...(isAdmin ? [
      { value: 'CLOSED', label: 'Closed', count: all ? groups.CLOSED.length : null },
      { value: 'REMOVED', label: 'Removed', count: all ? groups.REMOVED.length : null },
    ] : []),
  ];
  const shownTab = isAdmin || !['CLOSED', 'REMOVED'].includes(tab) ? tab : 'OPEN';
  const list = [...groups[shownTab]].sort(ORDER[sort]); // a sorted copy: the counts above stay as they are
  const bodyRef = useKeepScroll(`nearby|${shownTab}|${sort}|${animal}|${reporter}`, !!all && view === 'list');

  const sorts = SORTS.filter((s) => !(isAdmin && s.id === 'near'));
  const animalsHere = ANIMALS.filter((a) => (all || []).some((c) => c.animal === a.id));
  const reporterName = reporter ? (all || []).find((c) => c.reporter?.id === reporter)?.reporter?.name : '';
  const extra = (c) => {
    if (c.removed) return 'Removed' + (c.removedReason ? ': ' + c.removedReason : '');
    if (isAdmin && c.flagCount > 0 && !c.reviewed) return `⚑ Reported as fake by ${c.flagCount}`;
    return undefined;
  };

  return (
    <Screen>
      <AppBar title={isAdmin ? 'All SOS' : 'SOS near you'} back={false}
        sub={isAdmin ? 'Every SOS in the app' : (knowsPlace ? `Within ${radiusText(radiusKm).toLowerCase()} of ${viewer.real ? 'you' : viewer.name}` : `Around ${viewer.name} · set your place on Home`)}
        right={(
          <>
            {/* the radius sits up here, so all 3 segments below fit on a 390px phone */}
            {!isAdmin && (
              <button type="button" className="radius-chip" aria-label="Show SOS within" onClick={() => setSheet('radius')}>
                {radiusKm ? radiusText(radiusKm) : 'Any'} <Icon name="down" size={14} />
              </button>
            )}
            <button type="button" className="appbar-action" onClick={() => set({ view: view === 'list' ? 'map' : '' })}>
              <Icon name={view === 'list' ? 'map' : 'list'} size={20} />
              {view === 'list' ? 'Map' : 'List'}
            </button>
          </>
        )} />
      <div className="seg-bar">
        <Segments value={shownTab} onChange={(v) => set({ tab: v === 'OPEN' ? '' : v })} options={options} />
      </div>
      <div className="filter-row">
        <button type="button" className={`filter-chip${sort !== 'urgent' ? ' on' : ''}`} onClick={() => setSheet('sort')}>
          <Icon name="sort" size={15} /> {SORTS.find((s) => s.id === sort).label} <Icon name="down" size={14} />
        </button>
        <button type="button" className={`filter-chip${animal ? ' on' : ''}`} onClick={() => setSheet('animal')}>
          {animal ? `${animalOf(animal).emoji} ${animalOf(animal).label}` : 'All animals'} <Icon name="down" size={14} />
        </button>
        {reporter > 0 && (
          <button type="button" className="filter-chip on" aria-label="Show everyone's SOS again" onClick={() => set({ reporter: '' })}>
            By {firstName(reporterName || '') || `user #${reporter}`} <Icon name="close" size={14} />
          </button>
        )}
      </div>
      {error && !all && <Body><LoadError message={error} onRetry={load} /></Body>}
      {!error && !all && <Body><Loading kind="cases" /></Body>}
      {all && view === 'map' && (
        <div className="map-area">
          <CaseMap cases={list} viewer={viewer} radiusKm={isAdmin ? 0 : radiusKm} fill />
        </div>
      )}
      {all && view === 'list' && (
        <Body ref={bodyRef}>
          {list.length
            ? <div className="list top">{list.map((c) => <CaseRow key={c.id} c={c} showStatus extra={extra(c)} />)}</div>
            : (
              <Empty emoji="🐾" title="Nothing here"
                text={animal || reporter ? 'No SOS in this list for that choice.' : isAdmin ? 'No SOS in this list right now.' : `No SOS in this list within ${radiusText(radiusKm).toLowerCase()}.`}>
                {(animal || reporter > 0) && <Button variant="line" onClick={() => set({ animal: '', reporter: '' })}>Show all animals</Button>}
                {!animal && !reporter && !isAdmin && radiusKm > 0 && radiusKm < 50 && <Button variant="line" onClick={() => setRadius(50)}>Look up to 50 km</Button>}
              </Empty>
            )}
        </Body>
      )}
      <TabBar />
      <RadiusSheet open={sheet === 'radius'} onClose={() => setSheet(null)} />
      <Sheet open={sheet === 'sort'} onClose={() => setSheet(null)} title="Order of the list">
        {sorts.map((s) => (
          <Pick key={s.id} on={sort === s.id} title={s.label} sub={s.sub}
            onClick={() => pick({ sort: s.id === 'urgent' ? '' : s.id })} />
        ))}
      </Sheet>
      <Sheet open={sheet === 'animal'} onClose={() => setSheet(null)} title="Which animal?">
        <Pick on={!animal} title="All animals" onClick={() => pick({ animal: '' })} />
        {animalsHere.map((a) => (
          <Pick key={a.id} on={animal === a.id} icon={a.emoji} title={a.label}
            sub={`${(all || []).filter((c) => c.animal === a.id && !c.removed).length} SOS`}
            onClick={() => pick({ animal: a.id })} />
        ))}
      </Sheet>
    </Screen>
  );
}
