import { useEffect, useRef } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { forgetPage, justLoggedOut, pageAfterLogin, rememberPage, useAuth } from '../auth';

// Wraps pages that need a login. adminOnly = only the admin can open it.
// A guest goes to the Welcome screen the first time, then to Login. The page they wanted is remembered
// (rememberPage), so after the login, or after a new account and its email code, they come back here.
export default function Protected({ children, adminOnly = false }) {
  const { user, isAdmin } = useAuth();
  const location = useLocation();

  if (!user) {
    const from = location.pathname + location.search;
    if (!justLoggedOut()) rememberPage(from);
    const seen = localStorage.getItem('js-seen-welcome');
    return <Navigate to={seen ? '/login' : '/welcome'} state={{ from }} replace />;
  }
  if (adminOnly && !isAdmin) {
    return <Navigate to="/" state={{ alert: 'That page is for admins only.' }} replace />;
  }
  return children;
}

// The one place that moves a person on after a login (Login and Verify only save the token):
// back to the page they wanted, else Home.
function AfterLogin() {
  const to = useRef(pageAfterLogin()).current;
  useEffect(() => forgetPage(), []);
  return <Navigate to={to} replace />;
}

// Login, Register and the other guest pages: a logged-in user is moved on
export function GuestOnly({ children }) {
  const { user } = useAuth();
  return user ? <AfterLogin /> : children;
}
