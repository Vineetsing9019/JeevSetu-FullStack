// Forgot password: POST /api/auth/forgot-password sends a code by email, then the Reset screen opens.
// On the free public demo the server cannot send emails, so it says reset is off (403 with a message):
// then we show that message calmly with "Go to log in" (the demo logins are there) and "Create account" instead of a red error.
// The code is never shown on screen (the server does not send it back), so nobody can take over an account.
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
  const [demoNote, setDemoNote] = useState(''); // "password reset is off on the demo"
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm();

  async function send(form) {
    setError('');
    setDemoNote('');
    try {
      const data = await api('/auth/forgot-password', { method: 'POST', body: { email: form.email } });
      // same message whether or not the email has an account (so nobody can find out who has one)
      nav('/reset', { state: { email: form.email, notice: data?.message } });
    } catch (e) {
      if (e.status === 403) setDemoNote(e.message);
      else setError(e.message);
    }
  }

  if (demoNote) {
    return (
      <Screen>
        <AppBar title="" />
        <Body className="pad">
          <h1 className="page-title">Reset is off on the demo</h1>
          <p className="notice-line" role="status">{demoNote}</p>
          <Button block onClick={() => nav('/login')}>Go to log in</Button>
          <p className="center-note"><Link to="/register">Create an account</Link></p>
        </Body>
      </Screen>
    );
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
          <Button type="submit" block busy={isSubmitting}>{isSubmitting ? 'Sending…' : 'Send code'}</Button>
        </form>
        <p className="center-note"><Link to="/login">Back to log in</Link></p>
      </Body>
    </Screen>
  );
}
