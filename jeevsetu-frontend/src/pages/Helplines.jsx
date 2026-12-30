// Helplines: public emergency numbers + demo animal helplines. GET /api/helplines?city
// Demo rows have no Call button (the number is made up). A real mobile number also gets a WhatsApp button;
// 112, 101, short codes and landlines never do (whatsapp.js decides).
import { useCallback, useEffect, useState } from 'react';
import { api, query, savedFirst, useFresh } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { helpChat, myPlace } from '../whatsapp';
import { ALWAYS_HELPLINES, HELPLINE_ICON, HELPLINE_KINDS, isDemoPhone } from '../meta';
import { AppBar, Body, LinkButton, LoadError, Loading, Screen, Tag, WaButton, useTitle } from '../ui';

export default function Helplines() {
  useTitle('Helplines');
  const { user } = useAuth();
  const { viewer, knowsPlace } = useViewer();
  const place = myPlace(viewer, knowsPlace);
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  const path = '/helplines' + query({ city: user?.city });
  const load = useCallback(async () => {
    setError('');
    try {
      setList(await api(path));
    } catch (e) {
      setError(e.message);
    }
  }, [path]);
  useEffect(() => { load(); }, [load]);
  // The server may be asleep (up to 2 minutes): show the copy saved in this browser, or the one that came
  // with the app, when the answer is not here in half a second.
  useEffect(() => {
    const t = setTimeout(() => savedFirst(path).then((copy) => { if (copy) setList((now) => now || copy); }), 500);
    return () => clearTimeout(t);
  }, [path]);

  // 112 and 101 are always on screen, first. The list from the server follows, without repeating them.
  const fixed = ALWAYS_HELPLINES.map((h) => h.phone);
  const rows = [...ALWAYS_HELPLINES, ...(list || []).filter((h) => !fixed.includes(h.phone))];
  useFresh(load); // a saved copy was shown: load again when the real answer arrives

  return (
    <Screen>
      <AppBar title="Helplines" sub={user?.city ? `${user.city} and All India` : 'All cities'} />
      <Body>
        <div className="notice amber"><b>Public numbers, verify before calling.</b><span>Rows marked “Demo number” are made up for testing.</span></div>
        <div className="group mt-3">
          {rows.map((h) => (
              <div key={h.id} className="lrow">
                <span className="row-icon">{HELPLINE_ICON[h.kind] || '📞'}</span>
                <span className="row-main">
                  <b>{h.name}</b>
                  <small>{HELPLINE_KINDS[h.kind]} · {h.city} · {h.phone}</small>
                </span>
                {isDemoPhone(h)
                  ? <Tag tone="grey">Demo number</Tag>
                  : (
                    <span className="contact-btns">
                      <LinkButton size="sm" icon="phone" href={`tel:${h.phone}`}>Call</LinkButton>
                      <WaButton size="sm" href={helpChat(h, place)} label={`WhatsApp ${h.name}`} />
                    </span>
                  )}
              </div>
          ))}
        </div>
        {error && !list && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="rows" rows={4} text="Loading the other helplines…" />}
      </Body>
    </Screen>
  );
}
