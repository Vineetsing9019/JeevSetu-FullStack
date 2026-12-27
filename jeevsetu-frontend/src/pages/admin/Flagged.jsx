// Admin: SOS reported as fake, most reports first. Tap one to check it ("Keep, it's real" or Remove).
// GET /api/admin/cases/flagged
import { useCallback, useEffect, useState } from 'react';
import { apiAll } from '../../api';
import { AppBar, Body, CaseRow, Empty, LoadError, Loading, Screen, useTitle } from '../../ui';

export default function Flagged() {
  useTitle('Fake reports');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      setList(await apiAll('/admin/cases/flagged'));
    } catch (e) {
      setError(e.message);
    }
  }, []);
  useEffect(() => { load(); }, [load]);

  return (
    <Screen>
      <AppBar title="Reported as fake" sub="Open one to keep it or remove it" />
      <Body>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="cases" />}
        {list && list.length === 0 && <Empty emoji="✅" title="Nothing to check" text="No SOS is waiting for a review." />}
        {list && list.length > 0 && (
          <div className="list top">
            {list.map((c) => (
              <CaseRow key={c.id} c={c} showStatus
                extra={`⚑ Reported by ${c.flagCount} ${c.flagCount === 1 ? 'person' : 'people'}`} />
            ))}
          </div>
        )}
      </Body>
    </Screen>
  );
}
