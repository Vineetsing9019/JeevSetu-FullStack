// Notifications: someone is going, reached, at the vet, safe, new SOS near you...
// GET /api/notifications, then PUT /api/notifications/seen so the bell count goes back to 0.
// "New SOS near you" rows look the same, so each row about an SOS also says how that SOS stands NOW
// (Needs help / Someone is going / Safe ...): the ones that still need a helper stand out, the rest go quiet.
// The server sends that as caseStatus when it can; until then it is read from the lists the app loads anyway.
import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, query, recall, remember } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { usePulse } from '../pulse';
import { timeAgo } from '../geo';
import { STATUS } from '../meta';
import { AppBar, Body, Button, Empty, Icon, LoadError, Loading, Screen, StatusTag, Tag, useKeepScroll, useTitle } from '../ui';

const caseId = (link) => Number((String(link || '').match(/^\/case\/(\d+)/) || [])[1]) || 0;

export default function Notifications() {
  useTitle('Notifications');
  const nav = useNavigate();
  const { user, isAdmin } = useAuth();
  const { viewer } = useViewer();
  const { setUnseen } = usePulse();
  const key = 'notes|' + user.id;
  const [list, setList] = useState(() => recall(key)?.list || null);
  const [status, setStatus] = useState(() => recall(key)?.status || {}); // SOS id -> how it stands now
  const [error, setError] = useState('');
  const bodyRef = useKeepScroll('notes', !!list);

  const load = useCallback(async () => {
    setError('');
    try {
      const items = await api('/notifications');
      setList(items);
      remember(key, { list: items, status: recall(key)?.status || {} });
      if (items.some((n) => !n.seen)) {
        // mark all as seen; if this fails the list is still shown
        api('/notifications/seen', { method: 'PUT' }).then(() => setUnseen(0)).catch(() => {});
      }
      // how each SOS stands now: from the notification itself, else from the lists of SOS
      const now = {};
      items.forEach((n) => { if (n.caseStatus && caseId(n.link)) now[caseId(n.link)] = n.caseStatus; });
      if (items.some((n) => caseId(n.link) && !n.caseStatus)) {
        const asks = isAdmin
          ? [api('/admin/cases' + query({ status: 'ALL' }))]
          : [api('/cases' + query({ lat: viewer.lat, lng: viewer.lng, status: 'ALL' })), api('/cases/my'), api('/cases/helping')];
        const lists = await Promise.all(asks.map((p) => p.catch(() => [])));
        lists.flat().forEach((c) => { if (!now[c.id]) now[c.id] = c.removed ? 'REMOVED' : c.status; });
      }
      setStatus(now);
      remember(key, { list: items, status: now });
    } catch (e) {
      setError(e.message);
    }
  }, [setUnseen, key, isAdmin, viewer.lat, viewer.lng]);
  useEffect(() => { load(); }, [load]);

  return (
    <Screen>
      <AppBar title="Notifications" />
      <Body ref={bodyRef}>
        {error && !list && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="rows" />}
        {list && list.length === 0 && (
          <Empty emoji="🔔" title="No notifications yet" text="You will see here when someone helps your SOS, or a new SOS comes near you.">
            <Button variant="line" onClick={() => nav('/')}>Go home</Button>
          </Empty>
        )}
        {list && list.length > 0 && (
          <div className="list top">
            {list.map((n) => {
              const st = status[caseId(n.link)];
              const over = st && st !== 'OPEN'; // someone took it, it is safe, closed or removed: nothing left to do
              return (
                <button key={n.id} type="button" className={`lrow note-row${n.seen ? '' : ' unseen'}${over ? ' over' : ''}`} onClick={() => n.link && nav(n.link)}>
                  <span className="row-icon"><Icon name="bell" size={20} /></span>
                  <span className="row-main">
                    <b>{n.message}</b>
                    <small className="note-meta">
                      {st === 'REMOVED' && <Tag tone="grey">Removed</Tag>}
                      {st && STATUS[st] && <StatusTag status={st} />}
                      <span>{timeAgo(n.createdAt)}</span>
                    </small>
                  </span>
                  {n.link && <Icon name="right" size={18} className="row-chev" />}
                </button>
              );
            })}
          </div>
        )}
      </Body>
    </Screen>
  );
}
