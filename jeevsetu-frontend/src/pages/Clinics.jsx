// Vet clinics, nearest first, with a type filter. GET /api/clinics?lat&lng&type
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, query, savedFirst, useFresh } from '../api';
import { useViewer } from '../location';
import { CLINIC_ICON, CLINIC_TYPES } from '../meta';
import { fmtKm } from '../geo';
import { AppBar, Body, DemoTag, Empty, Icon, LoadError, Loading, Screen, Segments, useTitle } from '../ui';

const TYPES = [{ value: '', label: 'All' }, ...Object.keys(CLINIC_TYPES).map((k) => ({ value: k, label: CLINIC_TYPES[k].split(' ')[0] }))];

export default function Clinics() {
  useTitle('Vet clinics');
  const { viewer } = useViewer();
  const [type, setType] = useState('');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // the old list stays on screen (a little faded) while the new one loads, so nothing jumps
  const load = useCallback(async () => {
    setError('');
    setBusy(true);
    try {
      setList(await api('/clinics' + query({ lat: viewer.lat, lng: viewer.lng, type })));
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }, [viewer.lat, viewer.lng, type]);
  useEffect(() => { load(); }, [load]);
  useFresh(load);
  // The server may be asleep (up to 2 minutes): show the copy saved in this browser, or the one that came
  // with the app, when the answer is not here in half a second.
  useEffect(() => {
    const path = '/clinics' + query({ lat: viewer.lat, lng: viewer.lng, type });
    const t = setTimeout(() => savedFirst(path).then((copy) => {
      if (copy) setList((now) => now || (type ? copy.filter((k) => k.type === type) : copy));
    }), 500);
    return () => clearTimeout(t);
  }, [viewer.lat, viewer.lng, type]);

  return (
    <Screen>
      <AppBar title="Vet clinics" sub={`Nearest to ${viewer.real ? 'you' : viewer.name}`} />
      <div className="seg-bar"><Segments value={type} onChange={setType} options={TYPES} /></div>
      <Body>
        <p className="page-hint">Demo clinics for testing. Always call before you go.</p>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading />}
        {list && list.length === 0 && <Empty emoji="🏥" title="No clinics of this type" text="Try All to see every clinic." />}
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
