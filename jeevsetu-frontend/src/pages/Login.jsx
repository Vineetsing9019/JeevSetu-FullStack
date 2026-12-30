// Log in: POST /api/auth/login, then the token is saved and the person goes to the page they wanted (else Home).
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { useToast } from '../toast';
import { EMAIL, LOGIN_PASSWORD } from '../rules';
import { adminChat } from '../whatsapp';
import { AppBar, Body, Button, Field, Screen, WaButton, useTitle } from '../ui';
import GuestLinks from '../components/GuestLinks';

// The two demo accounts (outlined buttons, so "Log in" stays the one main button)
const DEMO = [
  { emoji: '🙋', label: 'Try as User', name: 'Amit', email: 'amit@gmail.com', password: 'Amit@123' },
  { emoji: '🛡️', label: 'Try as Admin', name: 'Vineet', email: 'vineet@gmail.com', password: 'Vineet@123' },
];

export default function Login() {
  useTitle('Log in');
  const { login } = useAuth();
  const toast = useToast();
  const nav = useNavigate();
  const [params] = useSearchParams();
  const [error, setError] = useState('');
  const [blocked, setBlocked] = useState(false); // the server said: this account is blocked
  const [demoBusy, setDemoBusy] = useState(''); // email of the demo chip being tried
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm();
  const busy = isSubmitting || !!demoBusy;

  async function signIn(form) {
    if (demoBusy) return; // already logging in: ignore a second tap
    setError('');
    setBlocked(false);
    try {
      const data = await api('/auth/login', { method: 'POST', body: { email: form.email, password: form.password } });
      login(data);
      // GuestOnly (components/Protected.jsx) now opens the page the person wanted, else Home
      toast.show('Welcome, ' + data.user.name.split(' ')[0] + '!', 'success');
    } catch (e) {
      if (e.data?.code === 'NOT_VERIFIED') {
        // the account is not verified yet: the server sent a new code, so go to the code screen
        nav('/verify', { state: { email: e.data.email, devCode: e.data.devCode, notice: e.message } });
        return;
      }
      setError(e.message);
      setBlocked(e.status === 403 && /blocked/i.test(e.message || ''));
    }
  }

  return (
    <Screen>
      <AppBar title="" onBack={() => nav('/welcome')} />
      <Body className="pad">
        <h1 className="page-title">Welcome back</h1>
        <p className="page-sub">Log in to help animals near you.</p>
        {params.get('expired') && <p className="notice-line">Please log in again.</p>}
        <form onSubmit={handleSubmit(signIn)} noValidate>
          <Field label="Email" error={errors.email?.message}>
            <input className="input" type="email" autoComplete="email" placeholder="you@gmail.com" {...register('email', EMAIL)} />
          </Field>
          <Field label="Password" error={errors.password?.message}>
            <input className="input" type="password" autoComplete="current-password" placeholder="Your password" {...register('password', LOGIN_PASSWORD)} />
          </Field>
          <p className="right-link"><Link to="/forgot">Forgot password?</Link></p>
          {error && <p className="form-error" role="alert">{error}</p>}
          {/* only when the site was built with an admin number (VITE_ADMIN_WHATSAPP); else nothing is shown */}
          {blocked && <WaButton block className="mb-wa" href={adminChat('blocked')}>Message the admin on WhatsApp</WaButton>}
          <Button type="submit" block busy={busy}>{isSubmitting ? 'Logging in…' : 'Log in'}</Button>
        </form>
        <p className="center-note">New here? <Link to="/register">Create an account</Link></p>

        <div className="demo-box">
          <p>Try the demo in one tap</p>
          <div className="demo-chips">
            {DEMO.map((d) => (
              <button key={d.email} type="button" className="chip" disabled={busy}
                onClick={async () => {
                  setDemoBusy(d.email);
                  await signIn({ email: d.email, password: d.password });
                  setDemoBusy('');
                }}>
                <span>{d.emoji}</span> {demoBusy === d.email ? 'Logging in…' : d.label} <small>({d.name})</small>
              </button>
            ))}
          </div>
        </div>
        <GuestLinks />
      </Body>
    </Screen>
  );
}
