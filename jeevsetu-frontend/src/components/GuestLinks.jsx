// For people without an account: emergency help must never be behind a login.
// Helplines, vet clinics and first aid are open pages (the API lets guests read them too).
import { Link } from 'react-router-dom';

export default function GuestLinks() {
  return (
    <nav className="guest-links" aria-label="Help without an account">
      <span>Need help now? No login needed:</span>
      <span className="guest-links-row">
        <Link to="/helplines">📞 Helplines</Link>
        <Link to="/clinics">🏥 Vet clinics</Link>
        <Link to="/help">🩹 First aid</Link>
      </span>
    </nav>
  );
}
