// Admin: every user with search, how many SOS they reported and helped, and Block / Unblock.
// GET /api/admin/users?q   PUT /api/admin/users/{id}/toggle-active
import { useEffect, useState } from 'react';
import { api, query } from '../../api';
import { useAuth } from '../../auth';
import { useToast } from '../../toast';
import ConfirmModal from '../../components/ConfirmModal';
import { AppBar, Avatar, Body, Button, Empty, LoadError, Loading, Screen, Tag, useTitle } from '../../ui';

export default function Users() {
  useTitle('Users');
  const { user: me } = useAuth();
  const toast = useToast();
  const [q, setQ] = useState('');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const [pick, setPick] = useState(null); // the user to block or unblock
  const [busy, setBusy] = useState(false);
  const [reload, setReload] = useState(0);
  const [searching, setSearching] = useState(false); // the old results are faded while new ones come

  // search 0.4 s after the admin stops typing
  useEffect(() => {
    setSearching(true);
    const t = setTimeout(() => {
      setError('');
      api('/admin/users' + query({ q: q.trim() }))
        .then(setList)
        .catch((e) => setError(e.message))
        .finally(() => setSearching(false));
    }, 400);
    return () => clearTimeout(t);
  }, [q, reload]);

  async function toggle() {
    setBusy(true);
    try {
      const saved = await api(`/admin/users/${pick.id}/toggle-active`, { method: 'PUT' });
      setList(list.map((u) => (u.id === saved.id ? { ...u, ...saved } : u)));
      toast.show(saved.active ? `${saved.name} can use the app again` : `${saved.name} is blocked`, 'success');
      setPick(null);
    } catch (e) {
      toast.show(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  }

  return (
    <Screen>
      <AppBar title="Users" sub={list ? `${list.length} ${list.length === 1 ? 'person' : 'people'}` : ''} />
      <div className="seg-bar">
        <input className="input" type="search" placeholder="Search by name or email" value={q} onChange={(e) => setQ(e.target.value)} maxLength={60} />
      </div>
      <Body>
        {error && <LoadError message={error} onRetry={() => setReload(reload + 1)} />}
        {!error && !list && <Loading />}
        {list && list.length === 0 && <Empty emoji="🔍" title="No users found" text="Try another name or email." />}
        {list && list.length > 0 && (
          <div className={'list top' + (searching ? ' busy' : '')} aria-busy={searching}>
            {list.map((u) => (
              <div key={u.id} className="lrow user-row">
                <Avatar name={u.name} size={40} />
                <span className="row-main">
                  <b>{u.name} {u.role === 'ADMIN' && <Tag tone="blue">Admin</Tag>} {!u.active && <Tag tone="red">Blocked</Tag>}</b>
                  <small>{u.email} · {u.phone}</small>
                  <small>{u.city} · {u.reports} reported · {u.helped} helped</small>
                </span>
                {u.id !== me.id && (
                  <Button variant="line" size="sm" onClick={() => setPick(u)}>{u.active ? 'Block' : 'Unblock'}</Button>
                )}
              </div>
            ))}
          </div>
        )}
      </Body>

      <ConfirmModal show={!!pick} onCancel={() => setPick(null)} onConfirm={toggle} busy={busy}
        danger={pick?.active} confirmText={pick?.active ? 'Block' : 'Unblock'}
        title={pick?.active ? `Block ${pick?.name}?` : `Unblock ${pick?.name}?`}
        text={pick?.active
          ? 'They are logged out and cannot log in until you unblock them. Their SOS stay.'
          : 'They can log in and use the app again.'} />
    </Screen>
  );
}
