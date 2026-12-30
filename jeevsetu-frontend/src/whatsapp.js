// Everything WhatsApp in one place. Only free "click to chat" links are used:
//   https://wa.me/919876543210?text=...   opens a chat with that number
//   https://wa.me/?text=...               lets the person pick a chat or a group
// No WhatsApp Business API, no key, no library, nothing on the server. On a phone the link opens the
// WhatsApp app; on a computer it opens WhatsApp Web.
// Rule: a shared message never carries anyone's phone number or email.
import { BASE } from './api';
import { mapLink } from './geo';
import { URGENCY, animal, caseTitle, firstName, isDemoPhone, placeText } from './meta';

/* ---------- numbers ---------- */
// "+91 98765-43210", "09876543210", "9876543210" -> "919876543210".
// Anything that is not an Indian mobile (10 digits starting 6-9) gives null, and the button is not shown:
// 112, 101, 1962, 1800 toll-free numbers, landlines with an STD code, made-up "98XXX-00001" numbers.
export function waPhone(phone) {
  const raw = String(phone ?? '');
  if (/[a-z]/i.test(raw)) return null; // "98XXX-00001", "ext. 12"
  let d = raw.replace(/\D/g, '');
  if (d.length === 12 && d.startsWith('91')) d = d.slice(2);
  else if (d.length === 11 && d.startsWith('0')) d = d.slice(1);
  return /^[6-9]\d{9}$/.test(d) ? '91' + d : null;
}
// "+919876543210" for a tel: link (null when it is not a mobile)
export const telPhone = (phone) => (waPhone(phone) ? '+' + waPhone(phone) : null);

/* ---------- the two links ---------- */
// a text that came back from the server may have Windows line ends (\r\n): WhatsApp gets plain \n
const enc = (text) => encodeURIComponent(String(text ?? '').replace(/\r\n?/g, '\n').normalize('NFC'));
// Chat with one known number. null when the number is not a real mobile.
export function waChat(phone, text) {
  const n = waPhone(phone);
  return n ? `https://wa.me/${n}?text=${enc(text)}` : null;
}
// The person picks the chat or the group.
export const waShare = (text) => `https://wa.me/?text=${enc(text)}`;

/* ---------- addresses inside the app (they work under /JeevSetu-FullStack/ on GitHub Pages too) ---------- */
export const appLink = (path = '') => window.location.origin + BASE + String(path).replace(/^\//, '');
// Link to one SOS (opens for people without an account too)
export const caseLink = (c) => appLink('case/' + c.id);

// Words typed by people (a landmark, an update) may hold a phone number or an email: they are not passed on.
export const noContacts = (text) => String(text ?? '')
  .replace(/[^\s@<>()]+@[^\s@<>()]+\.[a-z]{2,}/gi, '[email hidden]')
  .replace(/\+?\d(?:[\s()-]*\d){8,}/g, '[number hidden]');

/* ---------- 1. one SOS, written for a WhatsApp group ---------- */
// The last line says where things stand. null = nothing to share (closed or removed).
function sosLastLine(c) {
  if (c.status === 'OPEN') return 'Can you help?';
  if (c.status === 'GOING') return `${firstName(c.helper?.name || '') || 'A helper'} is on the way`;
  if (c.status === 'AT_VET') return `It is at ${noContacts(c.clinic?.name || c.clinicOther || 'a vet clinic')}`;
  if (c.status === 'SAFE') return 'It is safe now 💚';
  return null;
}
// "Near the temple, Station Road, Thane": the landmark / address, then the city when it is not in there already
export function sosPlace(c) {
  const place = noContacts(placeText(c));
  const city = String(c.city || '').trim();
  return city && !place.toLowerCase().includes(city.toLowerCase()) ? `${place}, ${city}` : place;
}
export function sosText(c) {
  const last = c && !c.removed ? sosLastLine(c) : null;
  if (!last) return null;
  const u = URGENCY[c.urgency];
  return [
    `${u?.emoji || '🆘'} Animal SOS${u ? ' · ' + u.label : ''}`,
    `${animal(c.animal).emoji} ${noContacts(caseTitle(c))}`,
    `📍 ${sosPlace(c)}`,
    `Map: ${mapLink(c.latitude, c.longitude)}`,
    `SOS ${c.code}: ${caseLink(c)}`,
    last,
  ].join('\n');
}
// null when the SOS is closed or removed: then there is no share button
export function sosShare(c) {
  const text = sosText(c);
  return text ? waShare(text) : null;
}

/* ---------- 3. one update from the timeline ---------- */
export function updateText(c, text) {
  return [
    `Update on animal SOS ${c.code} (${noContacts(caseTitle(c))}):`,
    `“${noContacts(text).trim()}”`,
    `See the SOS: ${caseLink(c)}`,
  ].join('\n');
}
export const updateShare = (c, text) => (c && !c.removed && c.status !== 'CLOSED' && text ? waShare(updateText(c, text)) : null);

/* ---------- reporter <-> helper (the server decides who gets the number) ---------- */
export const contactChat = (c) => waChat(c.contact?.phone,
  `Hi ${firstName(c.contact?.name || '')}, this is about the JeevSetu SOS ${c.code} (${caseTitle(c)}).`);

/* ---------- 2. a helpline or a clinic ---------- */
// place: the name of where the person is ("Thane station"), or nothing.
// sos: { id, code } when the clinic was opened from an SOS ("take it to a vet"): its link is added.
export function helpText(place, sos) {
  const lines = [`Hello, I need help for an injured animal${place ? ' near ' + noContacts(place) : ''}.`];
  if (sos?.id) lines.push(`${sos.code ? 'SOS ' + sos.code : 'The SOS'}: ${caseLink(sos)}`);
  return lines.join('\n');
}
// The place to name in the message: only one the person really has (not the demo place a new visitor starts on)
export const myPlace = (viewer, knowsPlace) => (knowsPlace && viewer?.name && !['Your live location', 'My place'].includes(viewer.name) ? viewer.name : '');
// null for 112 / 101 / landlines / short codes and for every demo row (its number is made up)
export const helpChat = (item, place, sos) => (isDemoPhone(item) ? null : waChat(item.phone, helpText(place, sos)));

/* ---------- 4. the admin: only when a number was given at build time (VITE_ADMIN_WHATSAPP) ---------- */
export const ADMIN_TEXT = {
  blocked: 'Hello, my JeevSetu account is blocked. Please check it.',
  help: 'Hello, I need help with the JeevSetu app.',
};
export const adminChat = (why = 'help') => waChat(import.meta.env.VITE_ADMIN_WHATSAPP, ADMIN_TEXT[why] || ADMIN_TEXT.help);

/* ---------- 5. the app itself ---------- */
export const APP_SHARE = {
  title: 'JeevSetu · Animal SOS',
  text: 'See a hurt or sick street animal? 🐾 Send an SOS with a photo on JeevSetu and people nearby come to help. Free, nothing to download.',
};
export const appShareLink = () => waShare(`${APP_SHARE.text}\n${appLink()}`);
// For <a href={appShareLink()} onClick={shareApp}>: the phone's own share sheet when there is one, else the link opens WhatsApp.
export function shareApp(event) {
  if (typeof navigator.share !== 'function') return;
  event.preventDefault();
  navigator.share({ ...APP_SHARE, url: appLink() }).catch(() => {}); // the person closed the sheet: nothing to do
}
