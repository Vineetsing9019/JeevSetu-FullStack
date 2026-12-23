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
  if (!options.method && loggedIn && SAME_FOR_ALL.test(path)) return readWithBackup(path, options);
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

// Vet clinics and helplines are the same for everybody, and they are what a person needs most with
// no signal. So for a logged-in user too, the last answer is saved, and when there is no internet
// (a network error, not a real answer from the server) that saved copy is shown.
const SAME_FOR_ALL = /^\/(clinics(\/\d+)?|helplines)(\?.*)?$/;
async function readWithBackup(path, options) {
  try {
    const data = await callApi(path, options);
    try {
      localStorage.setItem('js-cache:' + path, JSON.stringify(data));
    } catch {
      // browser storage is full: just skip saving
    }
    return data;
  } catch (e) {
    if (e.status) throw e; // a real answer from the server (404, 429 ...): show it
    const copy = await savedCopy(path);
    if (copy === undefined) throw e;
    window.dispatchEvent(new CustomEvent('js-saved-copy'));
    return copy;
  }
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
    const err = new Error(errorMessage(response, data));
    err.data = data;
    err.status = response.status;
    throw err;
  }
  return data;
}

// The server's error answer is ProblemDetail JSON: { title, status, detail, message }. Read the best text.
function errorMessage(response, data) {
  if (response.status === 429) {
    // too many tries (rate limit). Retry-After says how many seconds to wait.
    const wait = Number(response.headers.get('Retry-After'));
    if (wait > 0 && wait < 120) return `Too many tries. Please wait ${wait} seconds and try again.`;
    return 'Too many tries. Please wait a minute and try again.';
  }
  const text = data && typeof data === 'object' ? data.message || data.detail || data.title : '';
  if (text) return text;
  if (response.status === 413) return 'Photo must be 5 MB or smaller.';
  return 'Something went wrong. Please try again.';
}

// The free online server (Render) sleeps when nobody uses it and needs up to 1-2 minutes to wake up.
// 1. Any request slower than 2.5 s shows the "Waking up the free server…" bar (the "js-waking" event).
// 2. Each try gives up after 90 seconds (instead of spinning for ever).
// 3. A GET (it only reads, so it is safe to repeat) is tried again on a network error or 502/503/504,
//    for up to 3 minutes. options.retry = true lets an action like "I've reached" be tried once more too.
// 503 is also what our own API says while the demo data is still loading.
const SLOW_MS = 2500;
const TIMEOUT_MS = 90000;
let slowCount = 0; // how many requests are slow right now (the bar shows while this is above 0)

function setSlow(change) {
  slowCount += change;
  window.dispatchEvent(new CustomEvent('js-waking', { detail: slowCount > 0 }));
}

async function fetchOnce(url, options) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), TIMEOUT_MS);
  try {
    return await fetch(url, { ...options, signal: ctrl.signal });
  } finally {
    clearTimeout(timer);
  }
}

async function fetchWithWakeUp(url, options) {
  const isGet = !options.method || options.method === 'GET';
  const start = Date.now();
  let triesLeft = options.retry ? 1 : 0;
  let slow = false;
  const markSlow = () => {
    if (!slow) { slow = true; setSlow(1); }
  };
  const slowTimer = setTimeout(markSlow, SLOW_MS);
  try {
    while (true) {
      // no internet at all: say so at once instead of "waking the server" for 3 minutes
      if (navigator.onLine === false) throw new Error('You are offline. Please check your internet and try again.');
      try {
        const r = await fetchOnce(url, options);
        if (isGet && [502, 503, 504].includes(r.status) && Date.now() - start < 180000) throw new Error('waking');
        return r;
      } catch {
        if (navigator.onLine === false) throw new Error('You are offline. Please check your internet and try again.');
        const canTryAgain = isGet ? Date.now() - start < 180000 : triesLeft-- > 0;
        if (!canTryAgain) throw new Error('Cannot reach the server. Please check your internet and try again.');
        markSlow();
        await new Promise((res) => setTimeout(res, 4000));
      }
    }
  } finally {
    clearTimeout(slowTimer);
    if (slow) setSlow(-1);
  }
}

// Called once when the app opens: a tiny request that starts waking the free server,
// so it is (nearly) awake by the time the person logs in or sends an SOS. Errors are ignored.
export function wakeServer() {
  fetch(API_URL + '/api/ping').catch(() => {});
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
