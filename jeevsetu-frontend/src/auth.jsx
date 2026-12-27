import { createContext, useContext, useState } from 'react';

// Who is logged in. The token and user are kept in localStorage so a refresh keeps you logged in.
// (The token is the only thing the app keeps in the browser; all data comes from the API.)
const AuthContext = createContext(null);

// The page a guest wanted before they were sent to Welcome / Login / Register / the email code screen
// (a shared SOS link, My SOS ...). It is kept for this browser tab only, so it survives every hop of
// login -> create account -> email code, and GuestOnly (components/Protected.jsx) opens it after the login.
const AFTER_LOGIN = 'js-after-login';
const GUEST_PAGES = /^\/(login|register|verify|welcome|forgot|reset)(\/|\?|$)/;
export function rememberPage(path) {
  try {
    if (path && path.startsWith('/') && !path.startsWith('//') && !GUEST_PAGES.test(path)) sessionStorage.setItem(AFTER_LOGIN, path);
  } catch {
    // private window with storage off: the person just lands on Home
  }
}
export function pageAfterLogin() {
  try {
    return sessionStorage.getItem(AFTER_LOGIN) || '/';
  } catch {
    return '/';
  }
}
export function forgetPage() {
  try {
    sessionStorage.removeItem(AFTER_LOGIN);
  } catch {
    // nothing to forget
  }
}

// Saved copies of public lists (api.js, "js-cache:...") must never stop a login: when the browser's
// storage is full they are thrown away and the token is saved again.
function saveLogin(token, user) {
  const write = () => {
    localStorage.setItem('token', token);
    localStorage.setItem('user', JSON.stringify(user));
  };
  try {
    write();
  } catch {
    Object.keys(localStorage).filter((k) => k.startsWith('js-cache')).forEach((k) => localStorage.removeItem(k));
    write();
  }
}

// true for a moment after "Log out", so the page that was open is not remembered as "the page they wanted"
let loggedOutNow = false;
export const justLoggedOut = () => loggedOutNow;

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('user');
    return saved && localStorage.getItem('token') ? JSON.parse(saved) : null;
  });

  // data = { token, user } from the API (login or verify-email)
  function login(data) {
    saveLogin(data.token, data.user);
    setUser(data.user);
  }

  // after "Edit profile" or "Save location" the API sends the new UserDto
  function updateUser(newUser) {
    saveLogin(localStorage.getItem('token'), newUser);
    setUser(newUser);
  }

  function logout() {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    // logging out on purpose: the next login starts at Home, not on the page that was open
    forgetPage();
    loggedOutNow = true;
    setTimeout(() => { loggedOutNow = false; }, 1000);
    setUser(null);
  }

  const isAdmin = user?.role === 'ADMIN';
  return (
    <AuthContext.Provider value={{ user, isAdmin, login, logout, updateUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
