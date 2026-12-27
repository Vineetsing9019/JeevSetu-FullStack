// Admin: vet clinics list + Add / Edit sheet (the place is a map pin) + Delete.
// GET /api/clinics   POST /api/admin/clinics   PUT /api/admin/clinics/{id}   DELETE /api/admin/clinics/{id}
import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { api, query } from '../../api';
import { useViewer } from '../../location';
import { useToast } from '../../toast';
import { CLINIC_ICON, CLINIC_TYPES } from '../../meta';
import { ANY_PHONE, CHOOSE, CITY, CLINIC_ADDRESS, CLINIC_AREA, CLINIC_NAME, LATITUDE, LONGITUDE } from '../../rules';
import { fmtKm } from '../../geo';
import { PickMap } from '../../map';
import ConfirmModal from '../../components/ConfirmModal';
import { AppBar, Body, Button, DemoTag, Empty, Field, Foot, Icon, LoadError, Loading, Screen, Sheet, useTitle } from '../../ui';

const EMPTY = { name: '', type: 'PRIVATE', area: '', address: '', city: '', phone: '', open24h: false };

export default function AdminClinics() {
  useTitle('Manage clinics');
  const { viewer } = useViewer();
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(null); // null = closed, {} = new clinic, a clinic = edit it

  const load = useCallback(async () => {
    setError('');
    try {
      setList(await api('/clinics' + query({ lat: viewer.lat, lng: viewer.lng })));
    } catch (e) {
      setError(e.message);
    }
  }, [viewer.lat, viewer.lng]);
  useEffect(() => { load(); }, [load]);

  return (
    <Screen>
      <AppBar title="Manage clinics" sub={list ? `${list.length} clinics` : ''} />
      <Body>
        {error && <LoadError message={error} onRetry={load} />}
        {!error && !list && <Loading kind="rows" />}
        {list && list.length === 0 && <Empty emoji="🏥" title="No clinics yet" text="Add the first clinic with the button below." />}
        {list && list.length > 0 && (
          <div className="group mt-3">
            {list.map((k) => (
              <button key={k.id} type="button" className="lrow" onClick={() => setEditing(k)}>
                <span className="row-icon">{CLINIC_ICON[k.type]}</span>
                <span className="row-main"><b>{k.name}</b><small>{CLINIC_TYPES[k.type]} · {k.area}, {k.city} {k.demo && <DemoTag />}</small></span>
                <span className="row-value">{fmtKm(k.distanceKm)}</span>
                <Icon name="edit" size={18} className="row-chev" />
              </button>
            ))}
          </div>
        )}
      </Body>
      <Foot><Button block icon="plus" onClick={() => setEditing({})}>Add a clinic</Button></Foot>
      {editing && <ClinicSheet clinic={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); load(); }} />}
    </Screen>
  );
}

function ClinicSheet({ clinic, onClose, onSaved }) {
  const isNew = !clinic.id;
  const { viewer } = useViewer();
  const toast = useToast();
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  const start = isNew
    ? { ...EMPTY, latitude: viewer.lat, longitude: viewer.lng }
    : { ...clinic };
  const { register, handleSubmit, setValue, watch, formState: { errors, isSubmitting } } = useForm({ defaultValues: start });
  useEffect(() => {
    register('latitude', LATITUDE);
    register('longitude', LONGITUDE);
  }, [register]);
  const pin = { lat: Number(watch('latitude')), lng: Number(watch('longitude')) };
  const movePin = (p) => {
    setValue('latitude', p.lat, { shouldValidate: true });
    setValue('longitude', p.lng, { shouldValidate: true });
  };

  const [saveErr, setSaveErr] = useState('');
  async function save(form) {
    setSaveErr('');
    const body = {
      name: form.name, type: form.type, area: form.area, address: form.address, city: form.city,
      phone: form.phone, latitude: Number(form.latitude), longitude: Number(form.longitude), open24h: !!form.open24h,
    };
    try {
      await api(isNew ? '/admin/clinics' : '/admin/clinics/' + clinic.id, { method: isNew ? 'POST' : 'PUT', body });
      toast.show(isNew ? 'Clinic added' : 'Clinic saved', 'success', form.name);
      onSaved();
    } catch (e) {
      // e.g. 409 "This clinic is already in the list.": shown in the sheet, next to the Save button
      setSaveErr(e.message);
    }
  }

  async function remove() {
    setBusy(true);
    try {
      const res = await api('/admin/clinics/' + clinic.id, { method: 'DELETE' });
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
      <Sheet open={!confirm} onClose={onClose} title={isNew ? 'Add a clinic' : 'Edit clinic'}
        foot={(
          <>
            {!isNew && <Button variant="danger" icon="trash" onClick={() => setConfirm(true)}>Delete</Button>}
            <Button block type="submit" form="clinic-form" busy={isSubmitting}>{isNew ? 'Add clinic' : 'Save'}</Button>
          </>
        )}>
        <form id="clinic-form" onSubmit={handleSubmit(save)} noValidate>
          <Field label="Clinic name" error={errors.name?.message}>
            <input className="input" maxLength={80} placeholder="e.g. Happy Paws Clinic" {...register('name', CLINIC_NAME)} />
          </Field>
          <Field label="Type" error={errors.type?.message}>
            <select className="input" {...register('type', CHOOSE)}>
              {Object.keys(CLINIC_TYPES).map((k) => <option key={k} value={k}>{CLINIC_TYPES[k]}</option>)}
            </select>
          </Field>
          <Field label="Area" error={errors.area?.message}>
            <input className="input" maxLength={40} placeholder="e.g. Naupada" {...register('area', CLINIC_AREA)} />
          </Field>
          <Field label="Address" error={errors.address?.message}>
            <textarea className="input" rows={2} maxLength={200} placeholder="Street, landmark" {...register('address', CLINIC_ADDRESS)} />
          </Field>
          <Field label="City" error={errors.city?.message}>
            <input className="input" maxLength={40} placeholder="e.g. Thane" {...register('city', CITY)} />
          </Field>
          <Field label="Phone" error={errors.phone?.message}>
            <input className="input" type="tel" maxLength={16} placeholder="e.g. 022 2534 0000" {...register('phone', ANY_PHONE)} />
          </Field>
          <label className="switch-row">
            <span><b>Open 24x7</b></span>
            <input type="checkbox" className="switch" {...register('open24h')} />
          </label>
          <p className="field-label">Place on the map</p>
          <PickMap value={pin} onChange={movePin} height={200} />
          {(errors.latitude || errors.longitude) && <p className="field-error">Pick the place on the map.</p>}
          <Button variant="text" size="sm" icon="locate" onClick={() => movePin({ lat: viewer.lat, lng: viewer.lng })}>Use my location</Button>
          {saveErr && <p className="form-error mt-3" role="alert">{saveErr}</p>}
        </form>
      </Sheet>
      <ConfirmModal show={confirm} onCancel={() => setConfirm(false)} onConfirm={remove} busy={busy} danger
        confirmText="Delete" title="Delete this clinic?"
        text="Old SOS that went to this clinic keep its name. This cannot be undone." />
    </>
  );
}
