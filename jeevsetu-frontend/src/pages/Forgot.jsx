// Forgot password: POST /api/auth/forgot-password sends a code, then the Reset screen opens.
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { EMAIL } from '../rules';
import { AppBar, Body, Button, Field, Screen, useTitle } from '../ui';

export default function Forgot() {
  useTitle('Forgot password');
  const nav = useNavigate();
  const [error, setError] = useState('');
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm();

  async function send(form) {
    setError('');
    try {
      const data = await api('/auth/forgot-password', { method: 'POST', body: { email: form.email } });
      // same message whether or not the email has an account (so nobody can find out who has one)
      nav('/reset', { state: { email: form.email, devCode: data.devCode, notice: data.message } });
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <Screen>
      <AppBar title="" />
      <Body className="pad">
        <h1 className="page-title">Forgot password?</h1>
        <p className="page-sub">Enter your email. We will send you a 6-digit code to make a new password.</p>
        <form onSubmit={handleSubmit(send)} noValidate>
          <Field label="Email" error={errors.email?.message}>
            <input className="input" type="email" autoComplete="email" placeholder="you@gmail.com" {...register('email', EMAIL)} />
          </Field>
          {error && <p className="form-error" role="alert">{error}</p>}
          <Button type="submit" block busy={isSubmitting}>Send code</Button>
        </form>
        <p className="center-note"><Link to="/login">Back to log in</Link></p>
      </Body>
    </Screen>
  );
}
