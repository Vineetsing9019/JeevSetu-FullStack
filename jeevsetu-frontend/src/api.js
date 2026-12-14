// Talks to the Spring Boot API. Every call goes through here.
import { useEffect } from 'react';

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8086';

// "/" on your PC, "/JeevSetu-FullStack/" on GitHub Pages
export const BASE = import.meta.env.BASE_URL;

// The API sends photo links like "/api/photos/7". The photo itself is stored in MySQL.
export function photoSrc(photoUrl) {
  if (!photoUrl) return null;
  if (photoUrl.startsWith('http') || photoUrl.startsWith('blob:') || photoUrl.startsWith('data:')) return photoUrl;
  return API_URL + photoUrl;
}

// Builds "?lat=19.1&lng=72.9&status=OPEN" from an object. Empty values are left out.
export function query(params) {
  const parts = [];
  Object.keys(params).forEach((key) => {
    const value = params[key];
    if (value !== undefined && value !== null && value !== '') {
      parts.push(key + '=' + encodeURIComponent(value));
    }
  });
  return parts.length ? '?' + parts.join('&') : '';
}

// api('/cases')                                     -> GET
// api('/cases/3/help', { method: 'PUT' })
// api('/cases', { method: 'POST', body: formData })  (FormData is sent as multipart)
// Adds the login token, sends JSON, and throws an Error with the server's message when it fails.
export async function api(path, options = {}) {
  // a logged-in user always gets the real answer (their own distances, "I reported this as fake" ...)
  const loggedIn = !!localStorage.getItem('token');
  if (!options.method && !loggedIn && isPublicRead(path)) return readFast(path, options);
  return callApi(path, options);
}

// For guests only: public lists (one SOS from a shared link, clinics, helplines, stats) must not wait a
// minute while the free server wakes up. Every answer is saved in the browser; when the server is slow,
// the saved copy is shown at once (or, on a first visit, the copy saved when the site was built:
// public/snapshot.json). Then a "js-saved-copy" event shows "Showing a saved copy, updating…", and when the
// real answer arrives a "js-fresh" event tells the page to load again (see useFresh below).
// Logins, forms, "my" pages, admin pages and every logged-in read always wait for the server.
const PUBLIC_READ = /^\/(cases(\/counts|\/\d+)?|clinics(\/\d+)?|helplines|stats)(\?.*)?$/;
function isPublicRead(path) {
  return PUBLIC_READ.test(path);
}

let snapshot = null;
function loadSnapshot() {
  if (!snapshot) {
    snapshot = fetch(BASE + 'snapshot.json')
      .then((r) => (r.ok ? r.json() : {}))
      .catch(() => ({}));
  }
  return snapshot;
}

// The saved copy: first from this browser, else from snapshot.json (also looked up without the ?query part)
async function savedCopy(path) {
  try {
    const saved = localStorage.getItem('js-cache:' + path);
    if (saved) return JSON.parse(saved);
  } catch {
    // nothing saved
  }
  const snap = await loadSnapshot();
  return snap[path] !== undefined ? snap[path] : snap[path.split('?')[0]];
}

function readFast(path, options) {
  let usedSavedCopy = false;
  const fresh = callApi(path, options).then((data) => {
    try {
      localStorage.setItem('js-cache:' + path, JSON.stringify(data));
    } catch {
      // browser storage is full: just skip saving
    }
    // the saved copy was shown first: now the real answer is here, so the page loads again
    if (usedSavedCopy) window.dispatchEvent(new CustomEvent('js-fresh'));
    return data;
  });
  const useSaved = (c) => {
    usedSavedCopy = true;
    window.dispatchEvent(new CustomEvent('js-saved-copy'));
    return c;
  };
  const slow = new Promise((res) => setTimeout(res, 2500)).then(() => savedCopy(path));
  return new Promise((resolve, reject) => {
    let done = false;
    fresh
      .then((d) => {
        if (!done) { done = true; resolve(d); }
      })
      .catch((e) => {
        // a 4xx answer (like 404 "SOS not found") is a real answer: never hide it behind a saved copy
        if (e.status && e.status < 500) {
          if (!done) { done = true; reject(e); }
          return;
        }
        savedCopy(path).then((c) => {
          if (!done) { done = true; if (c !== undefined) resolve(useSaved(c)); else reject(e); }
        });
      });
    slow.then((c) => {
      if (!done && c !== undefined) { done = true; resolve(useSaved(c)); }
    });
  });
}

async function callApi(path, options = {}) {
  const token = localStorage.getItem('token');
  const headers = { ...(options.headers || {}) };
  let body = options.body;

  if (body && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(body);
  }
  if (token) headers['Authorization'] = 'Bearer ' + token;

  const response = await fetchWithWakeUp(API_URL + '/api' + path, { ...options, headers, body });

  if (response.status === 401 && token) {
    // the token is old, wrong, or the user was blocked: log out and go to the login page
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    window.location.href = BASE + 'login?expired=1';
    throw new Error('Please log in again.');
  }

  const text = await response.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = text;
  }

  if (!response.ok) {
    let message = (data && data.message) || 'Something went wrong. Please try again.';
    if (response.status === 413 && !(data && data.message)) message = 'Photo must be 5 MB or smaller.';
    const err = new Error(message);
    err.data = data;
    err.status = response.status;
    throw err;
  }
  return data;
}

// The free online server sleeps when nobody uses it and needs about a minute to wake up.
// While it wakes, fetch fails (or the host answers 502/503/504): wait and try again for up to 3 minutes,
// and tell the app to show a "waking up" bar. On your PC the first try works, so nothing changes.
// 503 is also what our own API says while the demo data is still loading.
async function fetchWithWakeUp(url, options) {
  const canRetry = !options.method || options.method === 'GET';
  const start = Date.now();
  let waking = false;
  try {
    while (true) {
      try {
        const r = await fetch(url, options);
        if (canRetry && [502, 503, 504].includes(r.status) && Date.now() - start < 180000) throw new Error('waking');
        return r;
      } catch {
        if (!canRetry || Date.now() - start > 180000) {
          throw new Error('Cannot reach the server. Please check your internet and try again.');
        }
        if (!waking) {
          waking = true;
          window.dispatchEvent(new CustomEvent('js-waking', { detail: true }));
        }
        await new Promise((res) => setTimeout(res, 4000));
      }
    }
  } finally {
    if (waking) window.dispatchEvent(new CustomEvent('js-waking', { detail: false }));
  }
}

// Pages call useFresh(load): when a saved copy was shown and the real answer arrives, load() runs again.
export function useFresh(load) {
  useEffect(() => {
    window.addEventListener('js-fresh', load);
    return () => window.removeEventListener('js-fresh', load);
  }, [load]);
}

// Date helpers for showing dates
export function niceDate(value) {
  if (!value) return '';
  return new Date(value).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
}

export function niceDateTime(value) {
  if (!value) return '';
  return new Date(value).toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
}
