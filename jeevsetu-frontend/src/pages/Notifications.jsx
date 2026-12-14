// Notifications: someone is going, reached, at the vet, safe, new SOS near you...
// GET /api/notifications, then PUT /api/notifications/seen so the bell count goes back to 0.
import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { usePulse } from '../pulse';
import { timeAgo } from '../geo';
import { AppBar, Body, Button, Empty, Icon, LoadError, Loading, Screen, useTitle } from '../ui';

export default function Notifications() {
  useTitle('Notifications');
  const nav = useNavigate();
  const { setUnseen } = usePulse();
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      const items = await api('/notifications');
      setList(items);
      if (items.some((n) => !n.seen)) {
        // mark all as seen; if this fails the list is still shown
        api('/notifications/seen', { method: 'PUT' }).then(() => setUnseen(0)).catch(() => {});
      }
    } catch (e) {
      setError(e.message);
    }
  }, [setUnseen]);
  useEffect(() => { load(); }, [load]);

  return (
    <Screen>
      <AppBar title="Notifications" />
      <Body>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading />}
        {list && list.length === 0 && (
          <Empty emoji="🔔" title="No notifications yet" text="You will see here when someone helps your SOS, or a new SOS comes near you.">
            <Button variant="line" onClick={() => nav('/')}>Go home</Button>
          </Empty>
        )}
        {list && list.length > 0 && (
          <div className="list top">
            {list.map((n) => (
              <button key={n.id} type="button" className={`lrow note-row${n.seen ? '' : ' unseen'}`} onClick={() => n.link && nav(n.link)}>
                <span className="row-icon"><Icon name="bell" size={20} /></span>
                <span className="row-main"><b>{n.message}</b><small>{timeAgo(n.createdAt)}</small></span>
                {n.link && <Icon name="right" size={18} className="row-chev" />}
              </button>
            ))}
          </div>
        )}
      </Body>
    </Screen>
  );
}
