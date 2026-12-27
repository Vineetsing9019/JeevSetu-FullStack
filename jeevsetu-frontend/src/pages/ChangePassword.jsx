// Change password: old one + a new one (the password rule, and not the same as the old one). PUT /api/me/password
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { useToast } from '../toast';
import { OLD_PASSWORD, PASSWORD, confirmOf } from '../rules';
import { AppBar, Body, Button, Field, Foot, Screen, useTitle } from '../ui';

export default function ChangePassword() {
  useTitle('Change password');
  const toast = useToast();
  const nav = useNavigate();
  const { login } = useAuth();
  const [error, setError] = useState('');
  const { register, handleSubmit, getValues, formState: { errors, isSubmitting } } = useForm();

  async function save(form) {
    setError('');
    try {
      const data = await api('/me/password', { method: 'PUT', body: { oldPassword: form.oldPassword, newPassword: form.newPassword } });
      // old login tokens stop working after a password change, so keep the new one the server sent
      if (data.token) login({ token: data.token, user: data.user });
      toast.show(data.message, 'success');
      nav('/profile', { replace: true }); // Back from Profile must not open the form again
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <Screen>
      <AppBar title="Change password" />
      <Body className="pad">
        <form id="password-form" onSubmit={handleSubmit(save)} noValidate>
          <Field label="Old password" error={errors.oldPassword?.message}>
            <input className="input" type="password" autoComplete="current-password" {...register('oldPassword', OLD_PASSWORD)} />
          </Field>
          <Field label="New password" error={errors.newPassword?.message} hint="8-20 characters with upper case, lower case, a number and a symbol.">
            <input className="input" type="password" autoComplete="new-password" maxLength={20}
              {...register('newPassword', {
                ...PASSWORD,
                validate: (v) => v !== getValues('oldPassword') || 'The new password must be different from the old one.',
              })} />
          </Field>
          <Field label="Confirm new password" error={errors.confirm?.message}>
            <input className="input" type="password" autoComplete="new-password" maxLength={20}
              {...register('confirm', confirmOf(() => getValues('newPassword')))} />
          </Field>
          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
      </Body>
      <Foot><Button block type="submit" form="password-form" busy={isSubmitting}>Change password</Button></Foot>
    </Screen>
  );
}
