// Edit profile: name, phone, city, address. GET /api/me to fill the form, PUT /api/me to save.
import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { useToast } from '../toast';
import { CITY, NAME, PHONE, PROFILE_ADDRESS, nameErrorFromServer } from '../rules';
import { AppBar, Body, Button, Field, Foot, LoadError, Loading, Screen, useTitle } from '../ui';

export default function EditProfile() {
  useTitle('Edit profile');
  const { updateUser } = useAuth();
  const toast = useToast();
  const nav = useNavigate();
  const [ready, setReady] = useState(false);
  const [loadError, setLoadError] = useState(''); // could not load my details: show "Try again"
  const [error, setError] = useState('');         // could not save
  const { register, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm();

  // fill the form with the saved details
  const load = useCallback(() => {
    setLoadError('');
    api('/me')
      .then((me) => {
        reset({ name: me.name, phone: me.phone, city: me.city, address: me.address || '' });
        setReady(true);
      })
      .catch((e) => setLoadError(e.message));
  }, [reset]);
  useEffect(() => { load(); }, [load]);

  async function save(form) {
    setError('');
    try {
      const me = await api('/me', { method: 'PUT', body: { name: form.name, phone: form.phone, city: form.city, address: form.address || null } });
      updateUser(me);
      toast.show('Profile saved', 'success');
      nav('/profile', { replace: true }); // Back from Profile must not open the form again
    } catch (e) {
      setError(nameErrorFromServer(e.message));
    }
  }

  return (
    <Screen>
      <AppBar title="Edit profile" />
      <Body className="pad">
        {!ready && !loadError && <Loading />}
        {!ready && loadError && <LoadError message={loadError} onRetry={load} />}
        {error && <p className="form-error" role="alert">{error}</p>}
        <form id="profile-form" onSubmit={handleSubmit(save)} noValidate hidden={!ready}>
          <Field label="Full name" error={errors.name?.message}>
            <input className="input" autoComplete="name" maxLength={40} {...register('name', NAME)} />
          </Field>
          <Field label="Mobile number" error={errors.phone?.message} hint="Shown only to the person who comes to help your SOS (or whose SOS you go to help), and to the admin.">
            <input className="input" type="tel" inputMode="numeric" maxLength={17} {...register('phone', PHONE)} />
          </Field>
          <Field label="City" error={errors.city?.message}>
            <input className="input" maxLength={40} {...register('city', CITY)} />
          </Field>
          <Field label="Address (optional)" error={errors.address?.message} hint="Never shown to other users.">
            <textarea className="input" rows={2} maxLength={200} {...register('address', PROFILE_ADDRESS)} />
          </Field>
        </form>
      </Body>
      {ready && <Foot><Button block type="submit" form="profile-form" busy={isSubmitting}>Save</Button></Foot>}
    </Screen>
  );
}
