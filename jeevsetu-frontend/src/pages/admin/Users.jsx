// Admin: every user with search, how many SOS they reported and helped, and Block / Unblock.
// GET /api/admin/users?q   PUT /api/admin/users/{id}/toggle-active
// Chips: All / Blocked / Not verified (the last one shows once the server sends "verified" for each user).
// ?id=7 shows one person (the link "See the reporter in Users" on an SOS). "N reported" opens that person's SOS.
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api, apiAll, niceDate, query } from '../../api';
import { useAuth } from '../../auth';
import { useToast } from '../../toast';
import ConfirmModal from '../../components/ConfirmModal';
import { AppBar, Avatar, Body, Button, Empty, LoadError, Loading, Screen, Segments, Tag, useTitle } from '../../ui';

export default function Users() {
  useTitle('Users');
  const { user: me } = useAuth();
  const toast = useToast();
  const [params, setParams] = useSearchParams();
  const onlyId = Number(params.get('id')) || 0;
  const show = ['blocked', 'new'].includes(params.get('show')) ? params.get('show') : 'all';
  const [q, setQ] = useState('');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const [pick, setPick] = useState(null); // the user to block or unblock
  const [openSos, setOpenSos] = useState([]); // that person's SOS that still need help
  const [alsoRemove, setAlsoRemove] = useState(false);
  const [busy, setBusy] = useState(false);
  const [reload, setReload] = useState(0);
  const [searching, setSearching] = useState(false); // the old results are faded while new ones come

  // search 0.4 s after the admin stops typing. The server looks in names and emails; a number
  // (3 digits or more) is looked up in the phone numbers here.
  const text = q.trim();
  const byPhone = /^[\d +-]{3,}$/.test(text);
  useEffect(() => {
    setSearching(true);
    let gone = false;
    const t = setTimeout(() => {
      setError('');
      apiAll('/admin/users' + query({ q: byPhone ? '' : text }))
        .then((all) => { if (!gone) setList(all); })
        .catch((e) => { if (!gone) setError(e.message); })
        .finally(() => { if (!gone) setSearching(false); });
    }, 400);
    return () => { gone = true; clearTimeout(t); };
  }, [text, byPhone, reload]);

  const digits = text.replace(/\D/g, '');
  const hasVerified = (list || []).some((u) => typeof u.verified === 'boolean');
  const blocked = (list || []).filter((u) => !u.active);
  const notVerified = (list || []).filter((u) => u.verified === false);
  let shown = list || [];
  if (byPhone) shown = shown.filter((u) => String(u.phone || '').replace(/\D/g, '').includes(digits));
  if (onlyId) shown = shown.filter((u) => u.id === onlyId);
  else if (show === 'blocked') shown = shown.filter((u) => !u.active);
  else if (show === 'new') shown = shown.filter((u) => u.verified === false);

  // Block: also look up the SOS of this person that are still open, to offer removing them
  const choose = async (u) => {
    setPick(u);
    setOpenSos([]);
    setAlsoRemove(false);
    if (!u.active || !u.reports) return;
    try {
      const all = await apiAll('/admin/cases' + query({ status: 'ALL' }));
      setOpenSos(all.filter((c) => c.reporter?.id === u.id && c.status === 'OPEN' && !c.removed));
    } catch {
      // the list did not load: Block still works, their SOS stay
    }
  };

  async function toggle() {
    setBusy(true);
    try {
      const saved = await api(`/admin/users/${pick.id}/toggle-active`, { method: 'PUT' });
      setList(list.map((u) => (u.id === saved.id ? { ...u, ...saved } : u)));
      let removed = 0;
      if (!saved.active && alsoRemove) {
        for (const c of openSos) {
          try {
            await api(`/admin/cases/${c.id}/remove`, { method: 'PUT', body: { reason: 'Account blocked' } });
            removed++;
          } catch {
            // this one stays; the admin can remove it from All SOS
          }
        }
      }
      toast.show(saved.active ? `${saved.name} can use the app again` : `${saved.name} is blocked`, 'success',
        removed ? `${removed} open SOS of theirs ${removed === 1 ? 'was' : 'were'} removed.` : '');
      setPick(null);
    } catch (e) {
      toast.show(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  }

  // "#148 · joined 23 Dec 2026": two people with the same (hidden) name can still be told apart
  const idLine = (u) => `#${u.id}${u.createdAt ? ` · joined ${niceDate(u.createdAt)}` : ''}`;
  const chips = [
    { value: 'all', label: 'All', count: list ? list.length : null },
    { value: 'blocked', label: 'Blocked', count: list ? blocked.length : null },
    ...(hasVerified ? [{ value: 'new', label: 'Not verified', count: notVerified.length }] : []),
  ];

  return (
    <Screen>
      <AppBar title="Users" sub={list ? `${shown.length} ${shown.length === 1 ? 'person' : 'people'}` : ''} />
      <div className="seg-bar users-bar">
        <input className="input" type="search" placeholder="Search by name, email or phone" aria-label="Search users" value={q} onChange={(e) => setQ(e.target.value)} maxLength={60} />
        {onlyId
          ? <button type="button" className="filter-chip on" onClick={() => setParams({}, { replace: true })}>Showing one person · Show everyone</button>
          : <Segments value={show} onChange={(v) => setParams(v === 'all' ? {} : { show: v }, { replace: true })} options={chips} />}
      </div>
      <Body>
        {error && <LoadError message={error} onRetry={() => setReload(reload + 1)} />}
        {!error && !list && <Loading kind="rows" />}
        {list && shown.length === 0 && (
          <Empty emoji="🔍" title={show === 'blocked' && !text ? 'Nobody is blocked' : 'No users found'}
            text={show === 'all' && !onlyId ? 'Try another name, email or phone number.' : 'Nobody in this list matches.'} />
        )}
        {list && shown.length > 0 && (
          <div className={'list top' + (searching ? ' busy' : '')} aria-busy={searching}>
            {shown.map((u) => (
              <div key={u.id} className="lrow user-row">
                <Avatar name={u.name} size={40} />
                <span className="row-main">
                  <b>
                    {u.name}
                    {u.role === 'ADMIN' && <Tag tone="blue">Admin</Tag>}
                    {!u.active && <Tag tone="red">Blocked</Tag>}
                    {u.verified === false && <Tag tone="grey">Not verified</Tag>}
                  </b>
                  <small>{u.email} · {u.phone}</small>
                  <small>
                    {u.city} · {u.reports > 0 ? <Link className="link" to={`/nearby?reporter=${u.id}`}>{u.reports} reported</Link> : '0 reported'} · {u.helped} helped
                  </small>
                  <small className="user-id">{idLine(u)}</small>
                </span>
                {u.id !== me.id && (
                  <Button variant="line" size="sm" onClick={() => choose(u)}>{u.active ? 'Block' : 'Unblock'}</Button>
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
          ? 'They are logged out and cannot log in until you unblock them.'
          : 'They can log in and use the app again.'}>
        {pick && <p className="sheet-text"><b>{pick.name}</b> · {idLine(pick)}<br />{pick.email} · {pick.phone}</p>}
        {pick?.active && openSos.length > 0 && (
          <label className="check-row">
            <input type="checkbox" checked={alsoRemove} onChange={(e) => setAlsoRemove(e.target.checked)} />
            <span>Also remove their {openSos.length} open SOS (hidden from everyone, reason “Account blocked”). You can restore them.</span>
          </label>
        )}
        {pick?.active && openSos.length === 0 && <p className="sheet-text">Their SOS stay as they are.</p>}
      </ConfirmModal>
    </Screen>
  );
}
