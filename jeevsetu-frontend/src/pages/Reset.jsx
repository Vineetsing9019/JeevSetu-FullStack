// Reset password: the code from the email + a new password. POST /api/auth/reset-password
import { useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useToast } from '../toast';
import { CODE, PASSWORD, confirmOf } from '../rules';
import CodeBoxes from '../components/CodeBoxes';
import { useCountdown } from './Verify';
import { AppBar, Body, Button, Field, Screen, useTitle } from '../ui';

export default function Reset() {
  useTitle('New password');
  const toast = useToast();
  const nav = useNavigate();
  const { state } = useLocation();
  const email = state?.email;
  const [devCode, setDevCode] = useState(state?.devCode || '');
  const [error, setError] = useState('');
  const [left, setLeft] = useCountdown(60);
  const { control, register, handleSubmit, getValues, formState: { errors, isSubmitting } } = useForm({ defaultValues: { code: '' } });

  if (!email) return <Navigate to="/forgot" replace />;

  async function change(form) {
    setError('');
    try {
      const data = await api('/auth/reset-password', { method: 'POST', body: { email, code: form.code, newPassword: form.newPassword } });
      toast.show(data.message, 'success');
      nav('/login', { replace: true });
    } catch (e) {
      setError(e.message);
    }
  }

  async function resend() {
    setError('');
    try {
      const data = await api('/auth/resend-code', { method: 'POST', body: { email, purpose: 'RESET_PASSWORD' } });
      setDevCode(data.devCode || '');
      setLeft(60);
      toast.show(data.message, 'success');
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <Screen>
      <AppBar title="" />
      <Body className="pad">
        <h1 className="page-title">Make a new password</h1>
        <p className="page-sub">If <b>{email}</b> has an account, we sent a 6-digit code to it. Enter it below.</p>
        <form onSubmit={handleSubmit(change)} noValidate>
          <Field label="6-digit code" error={errors.code?.message}>
            <Controller name="code" control={control} rules={CODE}
              render={({ field }) => <CodeBoxes value={field.value} onChange={field.onChange} onBlur={field.onBlur} />} />
          </Field>
          {devCode && <p className="demo-code">Demo mode: your code is <b>{devCode}</b></p>}
          <Field label="New password" error={errors.newPassword?.message} hint="8-20 characters with upper case, lower case, a number and a symbol.">
            <input className="input" type="password" autoComplete="new-password" maxLength={20} {...register('newPassword', PASSWORD)} />
          </Field>
          <Field label="Confirm new password" error={errors.confirm?.message}>
            <input className="input" type="password" autoComplete="new-password" maxLength={20}
              {...register('confirm', confirmOf(() => getValues('newPassword')))} />
          </Field>
          {error && <p className="form-error" role="alert">{error}</p>}
          <Button type="submit" block busy={isSubmitting}>Change password</Button>
        </form>
        <p className="center-note">
          {left > 0
            ? <>No code? You can ask for a new one in {left} s.</>
            : <button type="button" className="link-btn" onClick={resend}>Send a new code</button>}
        </p>
        <p className="center-note"><Link to="/login">Back to log in</Link></p>
      </Body>
    </Screen>
  );
}
