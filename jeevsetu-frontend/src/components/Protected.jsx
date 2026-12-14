import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth';

// Wraps pages that need a login. adminOnly = only the admin can open it.
// A guest goes to the Welcome screen the first time, then to Login. After login they come back here.
export default function Protected({ children, adminOnly = false }) {
  const { user, isAdmin } = useAuth();
  const location = useLocation();

  if (!user) {
    const seen = localStorage.getItem('js-seen-welcome');
    return <Navigate to={seen ? '/login' : '/welcome'} state={{ from: location.pathname + location.search }} replace />;
  }
  if (adminOnly && !isAdmin) {
    return <Navigate to="/" state={{ alert: 'That page is for admins only.' }} replace />;
  }
  return children;
}

// Login, Register and the other guest pages: a logged-in user goes straight home
export function GuestOnly({ children }) {
  const { user } = useAuth();
  return user ? <Navigate to="/" replace /> : children;
}
