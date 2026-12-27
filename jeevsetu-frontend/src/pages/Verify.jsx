// Email code screen after Register (or after logging in to a not-yet-verified account).
// POST /api/auth/verify-email gives the login token. "Send a new code" works again after 60 seconds.
import { useEffect, useRef, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { useToast } from '../toast';
import { CODE } from '../rules';
import CodeBoxes from '../components/CodeBoxes';
import { AppBar, Body, Button, Field, Screen, useTitle } from '../ui';

// 60, 59, 58 ... 0 seconds until a new code can be asked for
export function useCountdown(start) {
  const [left, setLeft] = useState(start);
  useEffect(() => {
    if (left <= 0) return undefined;
    const t = setTimeout(() => setLeft(left - 1), 1000);
    return () => clearTimeout(t);
  }, [left]);
  return [left, setLeft];
}

export default function Verify() {
  useTitle('Check your email');
  const { login } = useAuth();
  const toast = useToast();
  const { state } = useLocation();
  // the email comes from Register or Login; it is kept for a refresh of this page
  const email = state?.email || sessionStorage.getItem('js-verify-email');
  const [devCode, setDevCode] = useState(state?.devCode || '');
  const [error, setError] = useState('');
  const [left, setLeft] = useCountdown(60);
  const { control, handleSubmit, watch, formState: { errors, isSubmitting } } = useForm({ defaultValues: { code: '' } });
  // the 6th digit sends the code by itself (each full code once, so a wrong code is not sent in a loop)
  const code = watch('code');
  const tried = useRef('');
  useEffect(() => {
    if (/^\d{6}$/.test(code) && tried.current !== code && !isSubmitting) {
      tried.current = code;
      handleSubmit(verify)();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code]);

  useEffect(() => {
    if (email) sessionStorage.setItem('js-verify-email', email);
  }, [email]);

  if (!email) return <Navigate to="/register" replace />;

  async function verify(form) {
    setError('');
    try {
      const data = await api('/auth/verify-email', { method: 'POST', body: { email, code: form.code } });
      sessionStorage.removeItem('js-verify-email');
      login(data);
      // GuestOnly (components/Protected.jsx) now opens the page the person wanted, else Home
      toast.show('Your account is ready!', 'success', 'Welcome to JeevSetu.');
    } catch (e) {
      setError(e.message);
    }
  }

  async function resend() {
    setError('');
    try {
      const data = await api('/auth/resend-code', { method: 'POST', body: { email, purpose: 'VERIFY_EMAIL' } });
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
        <h1 className="page-title">Check your email</h1>
        {/* after Login the server says why we are here ("Please verify your email first...") */}
        {state?.notice && !state.notice.startsWith('We sent') && <p className="notice-line">{state.notice}</p>}
        <p className="page-sub">We sent a 6-digit code to <b>{email}</b>. Enter it below.</p>
        <form onSubmit={handleSubmit(verify)} noValidate>
          <Field label="6-digit code" error={errors.code?.message}>
            <Controller name="code" control={control} rules={CODE}
              render={({ field }) => <CodeBoxes value={field.value} onChange={field.onChange} onBlur={field.onBlur} />} />
          </Field>
          {devCode && <p className="demo-code">Test site: your code is <b>{devCode}</b></p>}
          {error && <p className="form-error" role="alert">{error}</p>}
          <Button type="submit" block busy={isSubmitting}>Verify</Button>
        </form>
        <p className="center-note">
          {left > 0
            ? <>No code? You can ask for a new one in {left} s.</>
            : <button type="button" className="link-btn" onClick={resend}>Send a new code</button>}
        </p>
        <p className="center-note"><Link to="/register">Use another email</Link></p>
      </Body>
    </Screen>
  );
}
