// Admin: helplines list + Add / Edit sheet + Delete.
// GET /api/helplines   POST /api/admin/helplines   PUT /api/admin/helplines/{id}   DELETE /api/admin/helplines/{id}
import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { api } from '../../api';
import { useToast } from '../../toast';
import { HELPLINE_ICON, HELPLINE_KINDS } from '../../meta';
import { ANY_PHONE, CHOOSE, HELPLINE_CITY, HELPLINE_NAME } from '../../rules';
import ConfirmModal from '../../components/ConfirmModal';
import { AppBar, Body, Button, DemoTag, Empty, Field, Foot, Icon, LoadError, Loading, Screen, Sheet, useTitle } from '../../ui';

export default function AdminHelplines() {
  useTitle('Manage helplines');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(null); // null = closed, {} = new, a helpline = edit it

  const load = useCallback(async () => {
    setError('');
    try {
      setList(await api('/helplines'));
    } catch (e) {
      setError(e.message);
    }
  }, []);
  useEffect(() => { load(); }, [load]);

  return (
    <Screen>
      <AppBar title="Manage helplines" sub={list ? `${list.length} numbers` : ''} />
      <Body>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="rows" />}
        {list && list.length === 0 && <Empty emoji="📞" title="No helplines yet" text="Add the first one with the button below." />}
        {list && list.length > 0 && (
          <div className="group mt-3">
            {list.map((h) => (
              <button key={h.id} type="button" className="lrow" onClick={() => setEditing(h)}>
                <span className="row-icon">{HELPLINE_ICON[h.kind]}</span>
                <span className="row-main"><b>{h.name}</b><small>{HELPLINE_KINDS[h.kind]} · {h.city} · {h.phone}</small></span>
                {h.demo && <DemoTag />}
                <Icon name="edit" size={18} className="row-chev" />
              </button>
            ))}
          </div>
        )}
      </Body>
      <Foot><Button block icon="plus" onClick={() => setEditing({})}>Add a helpline</Button></Foot>
      {editing && <HelplineSheet helpline={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); load(); }} />}
    </Screen>
  );
}

function HelplineSheet({ helpline, onClose, onSaved }) {
  const isNew = !helpline.id;
  const toast = useToast();
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm({
    defaultValues: isNew ? { name: '', kind: 'ANIMAL_HELPLINE', city: '', phone: '' } : { ...helpline },
  });

  const [saveErr, setSaveErr] = useState('');
  async function save(form) {
    setSaveErr('');
    const body = { name: form.name, kind: form.kind, city: form.city, phone: form.phone };
    try {
      await api(isNew ? '/admin/helplines' : '/admin/helplines/' + helpline.id, { method: isNew ? 'POST' : 'PUT', body });
      toast.show(isNew ? 'Helpline added' : 'Helpline saved', 'success', form.name);
      onSaved();
    } catch (e) {
      // e.g. 409 "This helpline is already in the list.": shown in the sheet, next to the Save button
      setSaveErr(e.message);
    }
  }

  async function remove() {
    setBusy(true);
    try {
      const res = await api('/admin/helplines/' + helpline.id, { method: 'DELETE' });
      toast.show(res.message, 'success');
      onSaved();
    } catch (e) {
      toast.show(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <Sheet open={!confirm} onClose={onClose} title={isNew ? 'Add a helpline' : 'Edit helpline'}
        foot={(
          <>
            {!isNew && <Button variant="danger" icon="trash" onClick={() => setConfirm(true)}>Delete</Button>}
            <Button block type="submit" form="helpline-form" busy={isSubmitting}>{isNew ? 'Add helpline' : 'Save'}</Button>
          </>
        )}>
        <form id="helpline-form" onSubmit={handleSubmit(save)} noValidate>
          <Field label="Name" error={errors.name?.message}>
            <input className="input" maxLength={60} placeholder="e.g. Thane animal helpline" {...register('name', HELPLINE_NAME)} />
          </Field>
          <Field label="Kind" error={errors.kind?.message}>
            <select className="input" {...register('kind', CHOOSE)}>
              {Object.keys(HELPLINE_KINDS).map((k) => <option key={k} value={k}>{HELPLINE_KINDS[k]}</option>)}
            </select>
          </Field>
          <Field label="City" error={errors.city?.message} hint='Write "All India" for a number that works everywhere.'>
            <input className="input" maxLength={40} placeholder="e.g. Thane" {...register('city', HELPLINE_CITY)} />
          </Field>
          <Field label="Phone" error={errors.phone?.message}>
            <input className="input" type="tel" maxLength={16} placeholder="e.g. 112" {...register('phone', ANY_PHONE)} />
          </Field>
          {saveErr && <p className="form-error mt-3" role="alert">{saveErr}</p>}
        </form>
      </Sheet>
      <ConfirmModal show={confirm} onCancel={() => setConfirm(false)} onConfirm={remove} busy={busy} danger
        confirmText="Delete" title="Delete this helpline?" text="This cannot be undone." />
    </>
  );
}
