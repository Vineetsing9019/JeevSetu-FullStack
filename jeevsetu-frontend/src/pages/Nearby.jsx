// SOS near you as a list or on a map (?view=map). For the admin: every SOS, also closed and removed ones.
// A user sees other people's SOS here (the server leaves out their own; those are on Home and in My SOS),
// so "Need help" here, the Nearby tab badge and "Need help near you" on Home are the same number.
// User: GET /api/cases?lat&lng&status=ALL&radiusKm   Admin: GET /api/admin/cases
import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api, query } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { RadiusSheet, radiusText } from '../shell';
import { CaseMap } from '../map';
import { AppBar, Body, CaseRow, Empty, Icon, LoadError, Loading, Screen, Segments, TabBar, useTitle } from '../ui';

export default function Nearby() {
  const { isAdmin } = useAuth();
  useTitle(isAdmin ? 'All SOS' : 'SOS near you');
  const { viewer, radiusKm } = useViewer();
  const [params, setParams] = useSearchParams();
  const view = params.get('view') === 'map' ? 'map' : 'list';
  const [tab, setTab] = useState('OPEN');
  const [all, setAll] = useState(null);
  const [error, setError] = useState('');
  const [radiusOpen, setRadiusOpen] = useState(false);

  const load = useCallback(async () => {
    setError('');
    try {
      const list = isAdmin
        ? await api('/admin/cases' + query({ status: 'ALL' }))
        : await api('/cases' + query({ lat: viewer.lat, lng: viewer.lng, status: 'ALL', radiusKm: radiusKm || undefined }));
      setAll(list);
    } catch (e) {
      setError(e.message);
    }
  }, [isAdmin, viewer.lat, viewer.lng, radiusKm]);
  useEffect(() => { load(); }, [load]);

  // the segments: Need help / Being helped / Safe (+ Closed and Removed for the admin)
  const live = (all || []).filter((c) => !c.removed);
  const groups = {
    OPEN: live.filter((c) => c.status === 'OPEN'),
    HELPED: live.filter((c) => c.status === 'GOING' || c.status === 'AT_VET'),
    SAFE: live.filter((c) => c.status === 'SAFE'),
    CLOSED: live.filter((c) => c.status === 'CLOSED'),
    REMOVED: (all || []).filter((c) => c.removed),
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
  const list = groups[tab];
  const toggleView = () => setParams(view === 'list' ? { view: 'map' } : {}, { replace: true });

  return (
    <Screen>
      <AppBar title={isAdmin ? 'All SOS' : 'SOS near you'} back={false}
        sub={isAdmin ? 'Every SOS in the app' : `Within ${radiusText(radiusKm).toLowerCase()} of ${viewer.real ? 'you' : viewer.name}`}
        right={(
          <>
            {/* the radius sits up here, so all 3 segments below fit on a 390px phone */}
            {!isAdmin && (
              <button type="button" className="radius-chip" aria-label="Show SOS within" onClick={() => setRadiusOpen(true)}>
                {radiusText(radiusKm)} <Icon name="down" size={14} />
              </button>
            )}
            <button type="button" className="appbar-action" onClick={toggleView}>
              <Icon name={view === 'list' ? 'map' : 'list'} size={20} />
              {view === 'list' ? 'Map' : 'List'}
            </button>
          </>
        )} />
      <div className="seg-bar">
        <Segments value={tab} onChange={setTab} options={options} />
      </div>
      {error && <Body><LoadError message={error} onRetry={load} /></Body>}
      {!error && !all && <Body><Loading /></Body>}
      {all && view === 'map' && (
        <div className="map-area">
          <CaseMap cases={list} viewer={viewer} radiusKm={isAdmin ? 0 : radiusKm} fill />
        </div>
      )}
      {all && view === 'list' && (
        <Body>
          {list.length
            ? <div className="list top">{list.map((c) => <CaseRow key={c.id} c={c} showStatus extra={isAdmin && c.flagCount > 0 && !c.reviewed ? `⚑ Reported as fake by ${c.flagCount}` : undefined} />)}</div>
            : <Empty emoji="🐾" title="Nothing here" text={isAdmin ? 'No SOS in this list right now.' : `No SOS in this list within ${radiusText(radiusKm).toLowerCase()}.`} />}
        </Body>
      )}
      <TabBar />
      <RadiusSheet open={radiusOpen} onClose={() => setRadiusOpen(false)} />
    </Screen>
  );
}
