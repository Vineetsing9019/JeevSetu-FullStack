// Vet clinics, nearest first, with a type filter. GET /api/clinics?lat&lng&type
// The chosen type is kept in the address (?type=NGO) and the list and scroll position are remembered,
// so coming Back from a clinic shows the list as it was left.
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api, query, recall, remember, savedFirst, useFresh } from '../api';
import { useViewer } from '../location';
import { CLINIC_ICON, CLINIC_TYPES } from '../meta';
import { fmtKm } from '../geo';
import { AppBar, Body, Button, DemoTag, Empty, Icon, LoadError, Loading, Screen, Segments, useKeepScroll, useTitle } from '../ui';

const TYPES = [{ value: '', label: 'All' }, ...Object.keys(CLINIC_TYPES).map((k) => ({ value: k, label: CLINIC_TYPES[k].split(' ')[0] }))];

export default function Clinics() {
  useTitle('Vet clinics');
  const { viewer } = useViewer();
  const [params, setParams] = useSearchParams();
  const type = CLINIC_TYPES[params.get('type')] ? params.get('type') : '';
  const setType = (t) => setParams(t ? { type: t } : {}, { replace: true });
  const path = '/clinics' + query({ lat: viewer.lat, lng: viewer.lng, type });
  const [list, setList] = useState(() => recall(path) || null);
  const asked = useRef(0);
  const bodyRef = useKeepScroll('clinics|' + type, !!list);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // the old list stays on screen (a little faded) while the new one loads, so nothing jumps
  const load = useCallback(async () => {
    setError('');
    setBusy(true);
    const mine = ++asked.current;
    try {
      const fresh = await api(path);
      if (mine !== asked.current) return; // another type or place was asked meanwhile
      remember(path, fresh);
      setList(fresh);
    } catch (e) {
      if (mine === asked.current) setError(e.message);
    } finally {
      if (mine === asked.current) setBusy(false);
    }
  }, [path]);
  useEffect(() => { load(); }, [load]);
  useFresh(load);
  // The server may be asleep (up to 2 minutes): show the copy saved in this browser, or the one that came
  // with the app, when the answer is not here in half a second.
  useEffect(() => {
    const t = setTimeout(() => savedFirst(path).then((copy) => {
      if (copy) setList((now) => now || (type ? copy.filter((k) => k.type === type) : copy));
    }), 500);
    return () => clearTimeout(t);
  }, [path, type]);

  return (
    <Screen>
      <AppBar title="Vet clinics" sub={`Nearest to ${viewer.real ? 'you' : viewer.name}`} />
      <div className="seg-bar"><Segments value={type} onChange={setType} options={TYPES} /></div>
      <Body ref={bodyRef}>
        <p className="page-hint">Demo clinics for testing. Always call before you go.</p>
        {error && !list && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="rows" />}
        {list && list.length === 0 && (
          <Empty emoji="🏥" title="No clinics of this type" text="There may be one of another type near you.">
            <Button variant="line" onClick={() => setType('')}>Show all clinics</Button>
          </Empty>
        )}
        {list && list.length > 0 && (
          <div className={'group' + (busy ? ' busy' : '')}>
            {list.map((k) => (
              <Link key={k.id} className="lrow" to={`/clinics/${k.id}`}>
                <span className="row-icon">{CLINIC_ICON[k.type] || '🏥'}</span>
                <span className="row-main">
                  <b>{k.name}</b>
                  <small>{CLINIC_TYPES[k.type]} · {k.area}{k.open24h ? ' · Open 24x7' : ''} {k.demo && <DemoTag />}</small>
                </span>
                {k.distanceKm != null && <span className="row-value">{fmtKm(k.distanceKm)}</span>}
                <Icon name="right" size={18} className="row-chev" />
              </Link>
            ))}
          </div>
        )}
      </Body>
    </Screen>
  );
}
