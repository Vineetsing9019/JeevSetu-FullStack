// My SOS: the ones I reported and the ones I am helping with. GET /api/cases/my and /api/cases/helping
// The chosen tab is kept in the address (?tab=helping) and the lists and scroll position are remembered,
// so coming Back from an SOS shows the list as it was left.
import { useCallback, useEffect, useState } from 'react';
import { Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { api, recall, remember } from '../api';
import { useAuth } from '../auth';
import { AppBar, Body, Button, CaseRow, Empty, LoadError, Loading, Screen, Segments, TabBar, useKeepScroll, useTitle } from '../ui';

export default function Mine() {
  useTitle('My SOS');
  const { user, isAdmin } = useAuth();
  const nav = useNavigate();
  const [params, setParams] = useSearchParams();
  const tab = params.get('tab') === 'helping' ? 'helping' : 'reported';
  const key = 'mine|' + user.id;
  const [lists, setLists] = useState(() => recall(key) || null); // { reported, helping }
  const [error, setError] = useState('');
  const bodyRef = useKeepScroll('mine|' + tab, !!lists);

  const load = useCallback(async () => {
    setError('');
    try {
      const [reported, helping] = await Promise.all([api('/cases/my'), api('/cases/helping')]);
      remember(key, { reported, helping });
      setLists({ reported, helping });
    } catch (e) {
      setError(e.message);
    }
  }, [key]);
  useEffect(() => { load(); }, [load]);

  // the admin has "All SOS" instead
  if (isAdmin) return <Navigate to="/nearby" replace />;

  const list = lists?.[tab];
  // one line that says what to do next, or why it is not in the public lists any more
  const extra = (c) => {
    if (c.removed) return 'Removed by admin' + (c.removedReason ? ': ' + c.removedReason : '');
    if (tab === 'helping' && c.status === 'GOING') return c.reached ? 'Next: take it to a vet, or mark it safe' : 'Next: tap “I’ve reached” when you get there';
    if (tab === 'helping' && c.status === 'AT_VET') return 'Next: mark it safe when the vet is done';
    if (tab === 'reported' && c.status === 'OPEN') return 'Nobody is going yet. Open it to ask friends';
    return undefined;
  };
  return (
    <Screen>
      <AppBar title="My SOS" back={false} />
      <div className="seg-bar">
        <Segments value={tab} onChange={(t) => setParams(t === 'helping' ? { tab: t } : {}, { replace: true })} options={[
          { value: 'reported', label: 'I reported', count: lists?.reported.length },
          { value: 'helping', label: "I'm helping", count: lists?.helping.length },
        ]} />
      </div>
      <Body ref={bodyRef}>
        {error && !list && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="cases" />}
        {list && list.length > 0 && (
          <div className="list top">
            {list.map((c) => <CaseRow key={c.id} c={c} showStatus extra={extra(c)} calm={!c.removed} />)}
          </div>
        )}
        {list && !list.length && tab === 'reported' && (
          <Empty emoji="📷" title="No SOS yet" text="When you report an animal, you can follow it here.">
            <Button variant="line" onClick={() => nav('/report')}>Report an animal</Button>
          </Empty>
        )}
        {list && !list.length && tab === 'helping' && (
          <Empty emoji="🤝" title="Not helping yet" text="Open an SOS near you and tap “I'm going to help”.">
            <Button variant="line" onClick={() => nav('/nearby')}>See SOS near you</Button>
          </Empty>
        )}
      </Body>
      <TabBar />
    </Screen>
  );
}
