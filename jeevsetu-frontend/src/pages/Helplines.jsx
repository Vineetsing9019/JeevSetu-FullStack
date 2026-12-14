// Helplines: public emergency numbers + demo animal helplines. GET /api/helplines?city
// Demo rows have no Call button (the number is made up).
import { useCallback, useEffect, useState } from 'react';
import { api, query, useFresh } from '../api';
import { useAuth } from '../auth';
import { HELPLINE_ICON, HELPLINE_KINDS, isDemoPhone } from '../meta';
import { AppBar, Body, Empty, LinkButton, LoadError, Loading, Screen, Tag, useTitle } from '../ui';

export default function Helplines() {
  useTitle('Helplines');
  const { user } = useAuth();
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      setList(await api('/helplines' + query({ city: user?.city })));
    } catch (e) {
      setError(e.message);
    }
  }, [user?.city]);
  useEffect(() => { load(); }, [load]);
  useFresh(load); // a saved copy was shown: load again when the real answer arrives

  return (
    <Screen>
      <AppBar title="Helplines" sub={user?.city ? `${user.city} and All India` : 'All cities'} />
      <Body>
        <div className="notice amber"><b>Public numbers, verify before calling.</b><span>Rows marked “Demo number” are made up for testing.</span></div>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading />}
        {list && list.length === 0 && <Empty emoji="📞" title="No helplines yet" text="The admin has not added any helplines." />}
        {list && list.length > 0 && (
          <div className="group mt-3">
            {list.map((h) => (
              <div key={h.id} className="lrow">
                <span className="row-icon">{HELPLINE_ICON[h.kind] || '📞'}</span>
                <span className="row-main">
                  <b>{h.name}</b>
                  <small>{HELPLINE_KINDS[h.kind]} · {h.city} · {h.phone}</small>
                </span>
                {isDemoPhone(h)
                  ? <Tag tone="grey">Demo number</Tag>
                  : <LinkButton size="sm" icon="phone" href={`tel:${h.phone}`}>Call</LinkButton>}
              </div>
            ))}
          </div>
        )}
      </Body>
    </Screen>
  );
}
