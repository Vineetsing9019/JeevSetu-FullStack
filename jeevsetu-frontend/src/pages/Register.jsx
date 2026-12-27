// Create an account: POST /api/auth/register sends a 6-digit code to the email, then the code screen opens.
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { CITY, EMAIL, NAME, PASSWORD, PHONE, confirmOf, nameErrorFromServer } from '../rules';
import { AppBar, Body, Button, Field, Screen, useTitle } from '../ui';

export default function Register() {
  useTitle('Create account');
  const nav = useNavigate();
  const [error, setError] = useState('');
  // onTouched: a wrong field says so as soon as the person leaves it, not only after "Create account"
  const { register, handleSubmit, getValues, formState: { errors, isSubmitting } } = useForm({ mode: 'onTouched' });
  const [showPw, setShowPw] = useState(false);

  async function save(form) {
    setError('');
    try {
      const body = { name: form.name, email: form.email, phone: form.phone, city: form.city, password: form.password };
      const data = await api('/auth/register', { method: 'POST', body });
      nav('/verify', { state: { email: data.email, devCode: data.devCode, notice: data.message } });
    } catch (e) {
      // a code was already sent to this email (less than 10 minutes ago): open the code screen for it
      if (e.status === 409 && e.message.startsWith('A code was already sent')) {
        nav('/verify', { state: { email: form.email, notice: e.message } });
        return;
      }
      setError(nameErrorFromServer(e.message));
    }
  }

  return (
    <Screen>
      <AppBar title="" />
      <Body className="pad">
        <h1 className="page-title">Create your account</h1>
        <p className="page-sub">It's free. We send a code to your email to check it is yours.</p>
        <form onSubmit={handleSubmit(save)} noValidate>
          <Field label="Full name" error={errors.name?.message}>
            <input className="input" autoComplete="name" placeholder="e.g. Amit Shah" maxLength={40} {...register('name', NAME)} />
          </Field>
          <Field label="Mobile number" error={errors.phone?.message} hint="Shown only to the person who comes to help your SOS (or whose SOS you go to help), and to the admin.">
            <input className="input" type="tel" inputMode="numeric" autoComplete="tel" placeholder="10-digit number" maxLength={17} {...register('phone', PHONE)} />
          </Field>
          <Field label="Email" error={errors.email?.message}>
            <input className="input" type="email" autoComplete="email" placeholder="you@gmail.com" maxLength={60} {...register('email', EMAIL)} />
          </Field>
          <Field label="City" error={errors.city?.message}>
            <input className="input" autoComplete="address-level2" placeholder="e.g. Thane" maxLength={40} {...register('city', CITY)} />
          </Field>
          <Field label="Password" error={errors.password?.message} hint="8-20 characters with upper case, lower case, a number and a symbol (like Amit@123).">
            <span className="pw-wrap">
              <input className="input" type={showPw ? 'text' : 'password'} autoComplete="new-password" placeholder="Make a password" maxLength={20} {...register('password', PASSWORD)} />
              <button type="button" className="pw-toggle" aria-pressed={showPw} onClick={() => setShowPw(!showPw)}>{showPw ? 'Hide' : 'Show'}</button>
            </span>
          </Field>
          <Field label="Confirm password" error={errors.confirm?.message}>
            <input className="input" type={showPw ? 'text' : 'password'} autoComplete="new-password" placeholder="Type it again" maxLength={20}
              {...register('confirm', confirmOf(() => getValues('password')))} />
          </Field>
          {error && <p className="form-error" role="alert">{error}</p>}
          <Button type="submit" block busy={isSubmitting}>Create account</Button>
        </form>
        <p className="center-note">Already have an account? <Link to="/login">Log in</Link></p>
      </Body>
    </Screen>
  );
}
