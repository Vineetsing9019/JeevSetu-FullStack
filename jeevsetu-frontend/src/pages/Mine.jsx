// My SOS: the ones I reported and the ones I am helping with. GET /api/cases/my and /api/cases/helping
import { useCallback, useEffect, useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { AppBar, Body, Button, CaseRow, Empty, LoadError, Loading, Screen, Segments, TabBar, useTitle } from '../ui';

export default function Mine() {
  useTitle('My SOS');
  const { isAdmin } = useAuth();
  const nav = useNavigate();
  const [tab, setTab] = useState('reported');
  const [reported, setReported] = useState(null);
  const [helping, setHelping] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      const [my, help] = await Promise.all([api('/cases/my'), api('/cases/helping')]);
      setReported(my);
      setHelping(help);
    } catch (e) {
      setError(e.message);
    }
  }, []);
  useEffect(() => { load(); }, [load]);

  // the admin has "All SOS" instead
  if (isAdmin) return <Navigate to="/nearby" replace />;

  const list = tab === 'reported' ? reported : helping;
  return (
    <Screen>
      <AppBar title="My SOS" back={false} />
      <div className="seg-bar">
        <Segments value={tab} onChange={setTab} options={[
          { value: 'reported', label: 'I reported', count: reported?.length },
          { value: 'helping', label: "I'm helping", count: helping?.length },
        ]} />
      </div>
      <Body>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading />}
        {list && list.length > 0 && (
          <div className="list top">
            {list.map((c) => (
              <CaseRow key={c.id} c={c} showStatus
                extra={c.removed ? 'Removed by admin' + (c.removedReason ? ': ' + c.removedReason : '') : undefined} />
            ))}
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
