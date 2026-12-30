// One SOS, like a product page: photo, progress tracker, where, what to do.
// Only one main button at the bottom, and it changes with the step (see PLAN.md 3.1). Extras sit behind ⋯.
import { useCallback, useEffect, useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { api, query, useFresh } from '../api';
import { rememberPage, useAuth } from '../auth';
import { useViewer } from '../location';
import { useToast } from '../toast';
import { Camera, cameraWorks } from '../camera';
import {
  ACTIVE, CLINIC_TYPES, CLOSE_REASONS, SAFE_FIRST, WILD_TEXT, caseTitle, closeReasonLabel, firstName, placeText, tipsFor,
} from '../meta';
import { CHOOSE, CLINIC_OTHER, FLAG_REASON, NOTE, REMOVE_REASON, UPDATE_TEXT, checkPhoto } from '../rules';
import { directionsLink, fmtKm, timeAgo } from '../geo';
import { dataUrlToBlob, fitPhoto, shrinkImage } from '../photo';
import { contactChat, sosPlace, sosShare, updateShare } from '../whatsapp';
import { CaseMap } from '../map';
import {
  AppBar, Body, Button, CasePhoto, DemoTag, Empty, Field, Fold, Foot, Icon, LinkButton, LoadError, Loading, MoreButton,
  Pick, Row, Screen, Sheet, Tag, Timeline, Tracker, UrgencyTag, WaButton, useTitle,
} from '../ui';

export default function CaseDetails() {
  const { id } = useParams();
  const { user, isAdmin } = useAuth();
  const { viewer, knowsPlace } = useViewer();
  const toast = useToast();
  const nav = useNavigate();
  const here = useLocation();
  const [data, setData] = useState(null); // { case, updates, nearClinics }
  const [error, setError] = useState('');
  const [flags, setFlags] = useState([]); // admin only: who reported it as fake, and why
  const [sheet, setSheet] = useState(null);
  const [busy, setBusy] = useState(false);
  const [delUpdate, setDelUpdate] = useState(null); // the update the person asked to delete
  const [posted, setPosted] = useState(''); // the update that was just posted (offered for WhatsApp)
  const c = data?.case;
  useTitle(c ? caseTitle(c) : 'SOS');

  const asked = useRef(0);
  const load = useCallback(async () => {
    const mine = ++asked.current; // a late answer to an older question (another SOS, another place) is dropped
    try {
      const d = await api('/cases/' + id + query({ lat: viewer.lat, lng: viewer.lng }));
      if (mine !== asked.current) return;
      setData(d);
      setError('');
      const f = isAdmin && d.case.flagCount > 0 ? await api('/admin/cases/' + id + '/flags') : [];
      if (mine === asked.current) setFlags(f);
    } catch (e) {
      if (mine === asked.current) setError(e.status === 404 ? 'not-found' : e.message);
    }
  }, [id, viewer.lat, viewer.lng, isAdmin]);
  useEffect(() => { load(); }, [load]);
  useFresh(load);

  // Live updates: while the SOS is still active and no pop-up is open, load it again every 30 seconds
  // (only while the tab is visible), so the reporter sees "Priya is going", "reached", "At the vet" appear.
  const live = !!c && ACTIVE.includes(c.status) && !c.removed;
  useEffect(() => {
    if (!live || sheet) return undefined;
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') load();
    }, 30000);
    return () => clearInterval(timer);
  }, [live, sheet, load]);

  const shut = () => setSheet(null);

  // Runs one action (I'm going, I've reached ...). On success: banner, close the sheet, load the SOS again.
  // retry: a lost connection (the free server waking up) is tried once more by api.js.
  async function act(path, options, title, body) {
    setBusy(true);
    try {
      await api(path, { ...options, retry: true });
      shut();
      toast.show(title, 'success', body);
      await load();
      return true;
    } catch (e) {
      // 409 = someone else was quicker ("Amit is already going to help. Thank you!") or a rule
      // ("You are already going to 2 SOS..."), 403 = not for this person, 404/410 = the SOS is gone.
      // That is news, not a mistake: show the new state and a calm message.
      if ([403, 404, 409, 410].includes(e.status)) {
        shut();
        await load();
        toast.show(e.message, 'info');
      } else {
        toast.show(e.message, 'danger');
      }
      return false;
    } finally {
      setBusy(false);
    }
  }

  if (error === 'not-found') {
    return (
      <Screen>
        <AppBar title="SOS" />
        <Body>
          <Empty emoji="🔍" title="SOS not found" text="It may have been removed by the admin.">
            <Button onClick={() => nav('/')}>Go home</Button>
          </Empty>
        </Body>
      </Screen>
    );
  }
  if (!c) {
    return (
      <Screen>
        <AppBar title="SOS details" />
        <Body>{error ? <LoadError message={error} onRetry={load} /> : <Loading kind="case" />}</Body>
      </Screen>
    );
  }

  const isReporter = !!user && c.reporter?.id === user.id;
  const isHelper = !!user && c.helper?.id === user.id;
  const active = ACTIVE.includes(c.status) && !c.removed;
  const flagged = c.flagCount > 0 && !c.reviewed;
  const who = (p) => (p && user && p.id === user.id ? 'You' : firstName(p?.name || 'Someone'));
  const clinicName = c.clinic?.name || c.clinicOther || 'a vet clinic';
  const dirs = directionsLink(c.latitude, c.longitude);
  const share = sosShare(c); // WhatsApp link for a group; null when the SOS is closed or removed
  // a guest on the default demo place is not really there, so "100 m away" would be wrong
  // and the reporter stood next to the animal: "100 m away" on their own SOS would only confuse
  const km = knowsPlace && !isReporter ? c.distanceKm : null;

  // One sentence that says where things stand.
  let statusLine = '';
  if (c.status === 'OPEN') statusLine = `Nobody is going yet. ${who(c.reporter)} reported it ${timeAgo(c.createdAt)}.`;
  if (c.status === 'GOING') {
    statusLine = isHelper
      ? (c.reached ? 'You reached the spot. Follow the first aid tips below.' : 'You are going. Tap “I’ve reached” when you get there.')
      : (c.reached
        ? `${who(c.helper)} reached the spot${c.reachedAt ? ' ' + timeAgo(c.reachedAt) : ''}.`
        : `${who(c.helper)} is going${c.goingAt ? ` (started ${timeAgo(c.goingAt)})` : ''}.`);
  }
  if (c.status === 'AT_VET') statusLine = `At ${clinicName}${c.atVetAt ? ' since ' + timeAgo(c.atVetAt).replace(' ago', '') : ''}. ${who(c.helper)} took it there.`;
  if (c.status === 'SAFE') statusLine = 'Safe now 💚 Thank you, everyone!';
  if (c.status === 'CLOSED') {
    const why = closeReasonLabel(c.closeReason);
    statusLine = why.startsWith('Closed') ? why + '.' : 'Closed: ' + why + '.';
  }

  // A written update can be deleted by the person who wrote it, or by the admin (a wrong or rude one).
  // Status lines ("Amit is going") are the record of what happened and stay.
  const canDelete = (u) => !!user && u.type !== 'STATUS' && !c.removed && (isAdmin || u.user?.id === user.id);
  // Only the reporter, the helper and the admin can add an update (the server refuses anyone else)
  const canUpdate = !!user && active && (isReporter || isHelper || isAdmin);

  /* ---------- the one main button (changes with the step) ---------- */
  const go = (path, title, body) => act(`/cases/${c.id}/${path}`, { method: 'PUT' }, title, body);
  let foot = null;
  if (!user) {
    if (active) foot = <><WaButton href={share}>Share</WaButton><Button block onClick={() => { rememberPage(here.pathname); nav('/login', { state: { from: here.pathname } }); }}>Log in to help</Button></>;
  } else if (isAdmin) {
    if (c.removed) {
      foot = <Button block icon="restore" onClick={() => setSheet('restore')}>Restore</Button>;
    } else if (flagged) {
      foot = (
        <>
          <Button variant="line" onClick={() => setSheet('remove')}>Remove</Button>
          <Button block busy={busy} onClick={() => act(`/admin/cases/${c.id}/keep`, { method: 'PUT' }, "Kept, it's real", 'The fake-report flags were cleared.')}>Keep, it's real</Button>
        </>
      );
    }
  } else if (!c.removed) {
    if (c.status === 'OPEN') {
      // the reporter: ask friends on WhatsApp (outlined, a WhatsApp button is never the main one) or tell more.
      // "Close this SOS" is the link under the status line.
      foot = isReporter
        ? (<><WaButton href={share}>Ask friends</WaButton><Button block icon="edit" onClick={() => setSheet('update')}>Add update</Button></>)
        : (<><WaButton href={share}>Share</WaButton><Button block onClick={() => setSheet('going')}>I'm going to help</Button></>);
    } else if (c.status === 'GOING' && isHelper) {
      foot = c.reached
        ? (<><Button variant="line" icon="edit" onClick={() => setSheet('update')}>Update</Button><Button block onClick={() => setSheet('vet')}>I took it to a vet</Button></>)
        : (<><LinkButton icon="nav" href={dirs}>Directions</LinkButton><Button block busy={busy} onClick={() => go('reached', '📍 You reached', 'Check the first aid tips on this page.')}>I've reached</Button></>);
    } else if (c.status === 'GOING' && isReporter) {
      foot = <Button block icon="edit" onClick={() => setSheet('update')}>Add update</Button>;
    } else if (c.status === 'AT_VET' && (isHelper || isReporter)) {
      foot = <Button block onClick={() => setSheet('safe')}>It's safe now</Button>;
    }
  }

  // Safe: nothing is left to do, so the good news can be passed on (outlined: this page then has no main button)
  if (!foot && !isAdmin && c.status === 'SAFE' && share) foot = <WaButton block href={share}>Share the good news</WaButton>;

  /* ---------- extra options, hidden behind ⋯ ---------- */
  const more = [];
  if (share) more.push(<Row key="wa" icon="whatsapp" title="Share on WhatsApp" sub="Send this SOS to a group or a friend" href={share} onClick={shut} />);
  more.push(<Row key="map" icon="nav" title="Open in Google Maps" href={dirs} onClick={shut} />);
  const updateInFoot = (c.status === 'GOING' && isReporter) || (c.status === 'GOING' && isHelper && c.reached) || (c.status === 'OPEN' && isReporter && !isAdmin);
  if (canUpdate && !updateInFoot) more.push(<Row key="upd" icon="edit" title="Add an update" onClick={() => setSheet('update')} />);
  if (!isAdmin && isHelper && c.status === 'GOING') {
    more.push(<Row key="safe" icon="check" title="It's safe, no vet needed" onClick={() => setSheet('safe')} />);
    more.push(<Row key="rel" icon="stop" title="I can't go anymore" sub="Someone else can help instead" onClick={() => setSheet('release')} />);
  }
  if (!isAdmin && isReporter && c.status === 'GOING') more.push(<Row key="rsafe" icon="check" title="It's safe now" onClick={() => setSheet('safe')} />);
  // the helper said "I'm going" but is not coming: the reporter (or the admin) can open the SOS for others again
  if ((isReporter || isAdmin) && !isHelper && c.status === 'GOING' && !c.removed) {
    more.push(<Row key="free" icon="stop" title="Free this SOS for another helper" sub={`If ${who(c.helper)} is not coming`} onClick={() => setSheet('free')} />);
  }
  if (!isAdmin && isReporter && c.status === 'OPEN' && !c.removed) more.push(<Row key="close" icon="close" title="Close this SOS" onClick={() => setSheet('close')} />);
  if (user && !isAdmin && !isReporter && !c.flaggedByMe && !c.reviewed && !c.removed) {
    more.push(<Row key="fake" icon="flag" title="Report as fake" onClick={() => setSheet('fake')} />);
  }
  if (isAdmin && !c.removed) {
    if (c.status === 'GOING' || c.status === 'AT_VET') more.push(<Row key="asafe" icon="check" title="Mark as safe" onClick={() => setSheet('safe')} />);
    if (c.status === 'OPEN') more.push(<Row key="aclose" icon="close" title="Close this SOS" onClick={() => setSheet('close')} />);
    if (!flagged) more.push(<Row key="rm" icon="trash" title="Remove this SOS" danger onClick={() => setSheet('remove')} />);
  }

  return (
    <Screen>
      <AppBar title="SOS details" sub={c.code} right={<MoreButton onClick={() => setSheet('more')} />} />
      <Body>
        <CasePhoto c={c} />
        <div className="case-head">
          <h1>{caseTitle(c)}</h1>
          <div className="case-head-meta">
            <UrgencyTag urgency={c.urgency} />
            {c.demo && <DemoTag />}
            <span>{km != null ? `${fmtKm(km)} away · ` : ''}{timeAgo(c.createdAt)}</span>
          </div>
        </div>

        {c.removed && (
          <div className="notice grey"><b>Removed by the admin</b><span>{c.removedReason || 'This was a fake or copied report.'}</span></div>
        )}
        {isAdmin && flagged && (
          <section className="box flag-box">
            <h3 className="box-title">⚑ Reported as fake by {c.flagCount} {c.flagCount === 1 ? 'person' : 'people'}</h3>
            {flags.map((f) => (
              <p key={f.user.id + f.createdAt} className="flag-line"><b>{f.user.name}</b>: {f.reason || 'No reason given'} <small>{timeAgo(f.createdAt)}</small></p>
            ))}
          </section>
        )}
        {c.wild && (
          <div className="notice amber wild"><b>⚠️ Wild animal</b><span>{WILD_TEXT} <Link to="/helplines">See helplines</Link></span></div>
        )}

        <section className="box">
          {c.status !== 'CLOSED' && <Tracker status={c.status} />}
          <p className={`status-line s-${c.status.toLowerCase()}`}>{statusLine}</p>
          {isHelper && c.status === 'GOING' && c.releaseAt && (
            <p className="status-action">
              No news from you by <b>{new Date(c.releaseAt).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit' })}</b>? Then the SOS opens for other helpers again. Tap “I’ve reached” or add an update to keep it.
            </p>
          )}
          {!isAdmin && isReporter && c.status === 'OPEN' && !c.removed && (
            <p className="status-action">
              Animal gone or already helped? <button type="button" className="link-btn" onClick={() => setSheet('close')}>Close this SOS</button>
            </p>
          )}
        </section>

        {c.contact && <ContactCard c={c} />}

        {c.status === 'SAFE' && c.safeNote && (
          <section className="box">
            <h3 className="box-title">How it is now</h3>
            <p className="quote">“{c.safeNote}”</p>
          </section>
        )}

        <section className="box">
          <h3 className="box-title">Where</h3>
          <a className="place-row" href={dirs} target="_blank" rel="noreferrer">
            <span className="row-icon"><Icon name="pin" /></span>
            <span className="row-main">
              <b>{placeText(c)}</b>
              <small>{km != null ? `${fmtKm(km)} from you · ` : ''}Get directions in Google Maps</small>
            </span>
            <Icon name="right" size={18} className="row-chev" />
          </a>
          <CaseMap cases={[c]} viewer={viewer} showMe={false} still height={150} maxZoom={15} />
        </section>

        {c.note && (
          <section className="box">
            <h3 className="box-title">What {who(c.reporter) === 'You' ? 'you' : who(c.reporter)} saw</h3>
            <p className="quote">“{c.note}”</p>
          </section>
        )}

        <div className="group">
          {active && (
            <Fold icon="🦺" title="Make it safe first" sub="For you and the animal" open={!c.wild && isHelper && !c.reached}>
              <ul className="tips">{SAFE_FIRST.map((t) => <li key={t}>{t}</li>)}</ul>
            </Fold>
          )}
          {!c.wild && (
            <Fold key={`aid-${isHelper && c.reached}`} icon="🩹" title="First aid until help comes" open={isHelper && c.reached && c.status === 'GOING'}>
              <ul className="tips">{tipsFor(c.problem).map((t) => <li key={t}>{t}</li>)}</ul>
            </Fold>
          )}
          <Fold icon="🕒" title="All updates" sub={`${data.updates.length} so far`}>
            {data.updates.length
              ? <Timeline updates={data.updates} locked={c.removed} canDelete={canDelete} onDelete={(u) => { setDelUpdate(u); setSheet('delUpdate'); }}
                  shareLink={(u) => (u.type === 'STATUS' ? null : updateShare(c, u.text))} />
              : <p className="hint">No updates yet.</p>}
          </Fold>
          {data.nearClinics.length > 0 && (
            <Fold icon="🏥" title="Vet clinics nearby" sub={`Nearest is ${fmtKm(data.nearClinics[0].distanceKm)} from the animal`}>
              {data.nearClinics.map((k) => (
                // the clinic page then knows which SOS this is about (its WhatsApp message carries the SOS link)
                <Link key={k.id} className="lrow" to={`/clinics/${k.id}`} state={active ? { sos: { id: c.id, code: c.code, place: sosPlace(c) } } : undefined}>
                  <span className="row-main"><b>{k.name}</b><small>{CLINIC_TYPES[k.type]}{k.open24h ? ' · Open 24x7' : ''}</small></span>
                  <span className="row-value">{fmtKm(k.distanceKm)}</span>
                </Link>
              ))}
            </Fold>
          )}
        </div>
        <p className="version">Reported by {who(c.reporter)}{c.helper ? ` · Helper: ${who(c.helper)}` : ''}</p>
        {isAdmin && c.reporter?.id && (
          <p className="version-link"><Link className="link" to={`/admin/users?id=${c.reporter.id}`}>See the reporter in Users</Link></p>
        )}
      </Body>
      {foot && <Foot>{foot}</Foot>}

      <Sheet open={sheet === 'more'} onClose={shut} title="More options">
        <div className="group flat">{more}</div>
      </Sheet>

      <Sheet open={sheet === 'going'} onClose={shut} title="Before you go"
        foot={<Button block busy={busy} onClick={() => go('help', '🙏 Thank you!', 'Everyone can see you are going. Tap Directions to start.')}>Yes, I'm going</Button>}>
        <p className="sheet-text">
          The animal is {c.distanceKm != null ? <b>{fmtKm(c.distanceKm)}</b> : 'near'} {c.distanceKm != null ? 'away' : ''}. Everyone will see that you are going.
        </p>
        <p className="sheet-text">The person who reported it will see your name and mobile number, and you will see theirs, so you can call each other.</p>
        {c.wild && <p className="notice amber wild-inline">{WILD_TEXT}</p>}
        <p className="sheet-label">Make it safe first</p>
        <ul className="tips">{SAFE_FIRST.map((t) => <li key={t}>{t}</li>)}</ul>
      </Sheet>

      <Sheet open={sheet === 'release'} onClose={shut} title="Can't go anymore?"
        foot={(
          <>
            <Button variant="line" busy={busy} onClick={() => go('release', 'Okay, no problem', 'Others can see this animal needs a helper again.')}>I can't go</Button>
            <Button block onClick={shut}>I'll still go</Button>
          </>
        )}>
        <p className="sheet-text">The SOS goes back to "Needs help" so someone else can go.</p>
      </Sheet>

      {/* Restore makes it public again and tells the reporter, so it asks first. "Keep it removed" is the main button. */}
      <Sheet open={sheet === 'restore'} onClose={shut} title="Show this SOS again?"
        foot={(
          <>
            <Button variant="line" busy={busy} onClick={() => act(`/admin/cases/${c.id}/restore`, { method: 'PUT' }, 'SOS restored', 'Everyone can see it again.')}>Restore</Button>
            <Button block onClick={shut}>Keep it removed</Button>
          </>
        )}>
        <p className="sheet-text">Everyone will see it again, and the reporter is told that it is back.</p>
        {c.removedReason && <p className="sheet-text">It was removed because: <b>{c.removedReason}</b>. This reason is not kept after a restore.</p>}
      </Sheet>

      <Sheet open={sheet === 'free'} onClose={shut} title="Free this SOS?"
        foot={(
          <>
            <Button variant="line" busy={busy} onClick={() => go('release', 'SOS is open again', 'People nearby can see it needs a helper.')}>Free it</Button>
            <Button block onClick={shut}>Keep {who(c.helper)}</Button>
          </>
        )}>
        <p className="sheet-text">
          {who(c.helper)} said “I’m going”{c.goingAt ? ` ${timeAgo(c.goingAt)}` : ''}. If they are not coming, free the SOS: it goes back to “Needs help”, people nearby are told, and someone else can go.
        </p>
        {c.contact && <p className="sheet-text">You can call or WhatsApp {who(c.helper)} first from the card on this page.</p>}
      </Sheet>

      <Sheet open={sheet === 'delUpdate' && !!delUpdate} onClose={shut} title="Delete this update?"
        foot={(
          <>
            <Button variant="line" busy={busy} onClick={() => act(`/cases/${c.id}/updates/${delUpdate.id}`, { method: 'DELETE' }, 'Update deleted')}>Delete</Button>
            <Button block onClick={shut}>Keep it</Button>
          </>
        )}>
        <p className="quote">“{delUpdate?.text}”</p>
        <p className="sheet-text mt-2">It is taken off this SOS for everyone. This cannot be undone.</p>
      </Sheet>

      {sheet === 'update' && (
        <UpdateSheet c={c} busy={busy} setBusy={setBusy} onClose={shut} onDone={load}
          onPosted={(text) => { setPosted(text); setSheet('posted'); }} />
      )}
      {/* right after posting: the update can go to a WhatsApp group too. "Done" is the main button. */}
      <Sheet open={sheet === 'posted' && !!posted} onClose={shut} title="Update posted"
        foot={(
          <>
            <WaButton href={updateShare(c, posted)} onClick={shut}>Share on WhatsApp</WaButton>
            <Button block onClick={shut}>Done</Button>
          </>
        )}>
        <p className="quote">“{posted}”</p>
        <p className="sheet-text mt-2">Everyone who opens this SOS can see it. You can also send it to a WhatsApp group.</p>
      </Sheet>
      {sheet === 'vet' && <VetSheet c={c} near={data.nearClinics} busy={busy} act={act} onClose={shut} />}
      {sheet === 'safe' && <SafeSheet c={c} busy={busy} act={act} onClose={shut} />}
      {sheet === 'close' && <CloseSheet c={c} busy={busy} act={act} onClose={shut} />}
      {sheet === 'fake' && <FakeSheet c={c} busy={busy} setBusy={setBusy} onClose={shut} onDone={load} />}
      {sheet === 'remove' && <RemoveSheet c={c} busy={busy} act={act} onClose={shut} />}
    </Screen>
  );
}

/* ---------- The reporter and the helper can call or WhatsApp each other ----------
   The server sends c.contact only to these two people, and only while someone is going or it is at the vet.
   role "helper" = the reporter is looking at the helper; role "reporter" = the helper is looking at the reporter. */
function ContactCard({ c }) {
  const { role, name, phone } = c.contact;
  // "+91 98765-43210" -> "9876543210": keep the digits, take the last 10 (the WhatsApp link is built in whatsapp.js)
  const digits = String(phone || '').replace(/\D/g, '').slice(-10);
  return (
    <section className="box contact-box">
      <span className="contact-who">
        <small>{role === 'helper' ? 'Your helper' : 'Reported by'}</small>
        <b>{name}</b>
      </span>
      {digits.length === 10 && (
        <span className="contact-btns">
          <LinkButton size="sm" icon="phone" href={`tel:+91${digits}`}>Call</LinkButton>
          <WaButton size="sm" href={contactChat(c)}>WhatsApp</WaButton>
        </span>
      )}
    </section>
  );
}

/* ---------- Add update: text (2-500) and an optional photo ---------- */
// What was typed (and the photo) is kept per SOS until it is posted, so Back, X or a call coming in
// does not lose it: open "Add update" again and it is still there.
const updateDrafts = new Map();
function UpdateSheet({ c, busy, setBusy, onClose, onDone, onPosted }) {
  const toast = useToast();
  const kept = updateDrafts.get(c.id);
  const { register, handleSubmit, watch, formState: { errors } } = useForm({ defaultValues: { text: kept?.text || '' } });
  const [photo, setPhoto] = useState(() => (kept?.blob ? { blob: kept.blob, url: URL.createObjectURL(kept.blob) } : null)); // { blob, url }
  useEffect(() => {
    const sub = watch((v) => updateDrafts.set(c.id, { ...updateDrafts.get(c.id), text: v.text }));
    return () => sub.unsubscribe();
  }, [watch, c.id]);
  const [photoErr, setPhotoErr] = useState('');
  const fileRef = useRef(null);   // gallery (no "capture")
  const cameraRef = useRef(null); // the phone's camera app (capture="environment")
  const [cam, setCam] = useState(false);

  // free the old preview from memory when the photo changes or the sheet closes
  useEffect(() => () => { if (photo) URL.revokeObjectURL(photo.url); }, [photo]);

  const keepPhoto = (blob) => {
    const problemText = checkPhoto(blob);
    if (problemText) { setPhotoErr(problemText); return; }
    setPhoto({ blob, url: URL.createObjectURL(blob) });
    updateDrafts.set(c.id, { ...updateDrafts.get(c.id), blob });
    setPhotoErr('');
  };
  const onFile = async (e) => {
    const f = e.target.files?.[0];
    e.target.value = '';
    if (!f) return;
    try {
      keepPhoto(await shrinkImage(f, 1000));
    } catch {
      setPhotoErr('Photo must be a JPG, PNG or WEBP image.');
    }
  };

  async function post(form) {
    const data = new FormData();
    data.append('text', form.text);
    if (photo) data.append('photo', photo.blob, 'update.jpg');
    setBusy(true);
    try {
      await api(`/cases/${c.id}/updates`, { method: 'POST', body: data });
      updateDrafts.delete(c.id);
      onClose();
      // the parent then offers "Share on WhatsApp" for this update (when the SOS can still be shared)
      if (updateShare(c, form.text)) onPosted?.(form.text);
      else toast.show('Update posted', 'success');
      onDone();
    } catch (e) {
      // 403 "Only the reporter, the helper or the admin can post an update here." (e.g. the helper was
      // changed meanwhile), 404/409/410 the SOS moved on: calm news, the sheet closes and the page reloads
      if ([403, 404, 409, 410].includes(e.status)) {
        onClose();
        onDone();
        toast.show(e.message, 'info');
        return;
      }
      toast.show(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  }

  return (
    <Sheet open sticky onClose={onClose} title="Add an update"
      foot={<Button block type="submit" form="update-form" busy={busy}>Post update</Button>}>
      <form id="update-form" onSubmit={handleSubmit(post)} noValidate>
        <Field label="What is happening?" error={errors.text?.message}>
          <textarea className="input" rows={3} maxLength={500} placeholder="e.g. Gave it water. Waiting for an auto." {...register('text', UPDATE_TEXT)} />
        </Field>
      </form>
      <input ref={fileRef} type="file" accept="image/*" hidden onChange={onFile} />
      <input ref={cameraRef} type="file" accept="image/*" capture="environment" hidden onChange={onFile} />
      {photo && <img className="sheet-photo" src={photo.url} alt="" />}
      {photoErr && <p className="form-error">{photoErr}</p>}
      <Button variant="text" size="sm" icon="camera" onClick={() => (cameraWorks() ? setCam(true) : cameraRef.current?.click())}>
        {photo ? 'Change photo' : 'Add a photo (optional)'}
      </Button>
      <Camera open={cam} max={1000} onClose={() => setCam(false)}
        onGallery={() => { setCam(false); fileRef.current?.click(); }}
        onShot={(url) => { fitPhoto(dataUrlToBlob(url)).then(keepPhoto).catch(() => setPhotoErr('Could not use this photo. Please try again.')); setCam(false); }} />
    </Sheet>
  );
}

/* ---------- Took it to a vet: pick a clinic, or type its name ---------- */
function VetSheet({ c, near, busy, act, onClose }) {
  const [list, setList] = useState(near);
  const { register, handleSubmit, setValue, watch, getValues, formState: { errors } } = useForm({ defaultValues: { pick: '', clinicOther: '' } });
  useEffect(() => { register('pick', CHOOSE); }, [register]);
  const pick = watch('pick');

  // more clinics, nearest to the animal first
  useEffect(() => {
    api('/clinics' + query({ lat: c.latitude, lng: c.longitude })).then((all) => setList(all.slice(0, 8))).catch(() => {});
  }, [c.latitude, c.longitude]);

  const save = (form) => {
    const body = form.pick === 'other' ? { clinicOther: form.clinicOther } : { clinicId: Number(form.pick) };
    act(`/cases/${c.id}/at-vet`, { method: 'PUT', body }, '🏥 Great work!', 'Mark it safe when the vet is done.');
  };

  return (
    <Sheet open sticky onClose={onClose} title="Which clinic?"
      foot={<Button block type="submit" form="vet-form" busy={busy}>Save</Button>}>
      <form id="vet-form" onSubmit={handleSubmit(save, () => document.querySelector('#vet-form .field-error')?.scrollIntoView({ block: 'center' }))} noValidate>
        {/* the hint and the error sit above the list, so they are on screen whatever the length of the list */}
        {errors.pick
          ? <p className="field-error pick-first" role="alert">Pick a clinic, or “Another clinic” and type its name.</p>
          : <p className="sheet-text">Pick the clinic you took it to.</p>}
        {list.map((k) => (
          <Pick key={k.id} on={pick === String(k.id)} icon="🏥" title={k.name}
            sub={`${CLINIC_TYPES[k.type]}${k.distanceKm != null ? ` · ${fmtKm(k.distanceKm)}` : ''}`}
            onClick={() => setValue('pick', String(k.id), { shouldValidate: true })} />
        ))}
        <Pick on={pick === 'other'} icon="➕" title="Another clinic" onClick={() => setValue('pick', 'other', { shouldValidate: true })} />
        {pick === 'other' && (
          <Field label="Clinic name" error={errors.clinicOther?.message}>
            <input className="input" autoFocus maxLength={100} placeholder="e.g. Ambernath gaushala"
              {...register('clinicOther', {
                // only needed when "Another clinic" is picked
                validate: (v) => getValues('pick') !== 'other' || CLINIC_OTHER.validate(v),
                setValueAs: CLINIC_OTHER.setValueAs,
              })} />
          </Field>
        )}
      </form>
    </Sheet>
  );
}

/* ---------- It's safe now: optional note (max 300) ---------- */
function SafeSheet({ c, busy, act, onClose }) {
  const { register, handleSubmit, formState: { errors } } = useForm();
  const save = (form) => act(`/cases/${c.id}/safe`, { method: 'PUT', body: { note: form.note || null } }, '💚 Marked safe', 'Thank you for helping!');
  return (
    <Sheet open sticky onClose={onClose} title="Is it safe now?"
      foot={<Button block type="submit" form="safe-form" busy={busy}>Mark safe</Button>}>
      <form id="safe-form" onSubmit={handleSubmit(save)} noValidate>
        <Field label="How is it now? (optional)" error={errors.note?.message}>
          <textarea className="input" rows={3} maxLength={300} placeholder="e.g. Wound cleaned, back on its street." {...register('note', NOTE)} />
        </Field>
      </form>
    </Sheet>
  );
}

/* ---------- Close this SOS: a reason. "Keep it open" is the main button, Close is outlined ---------- */
function CloseSheet({ c, busy, act, onClose }) {
  const { user } = useAuth();
  // "I reported it by mistake" is only true for the reporter (the admin can close other people's SOS)
  const reasons = CLOSE_REASONS.filter((r) => r.id !== 'WRONG_REPORT' || c.reporter?.id === user?.id);
  const { register, handleSubmit, setValue, watch, formState: { errors } } = useForm({ defaultValues: { reason: '' } });
  useEffect(() => { register('reason', CHOOSE); }, [register]);
  const reason = watch('reason');
  const save = (form) => act(`/cases/${c.id}/close`, { method: 'PUT', body: { reason: form.reason } }, 'SOS closed');
  return (
    <Sheet open onClose={onClose} title="Close this SOS?"
      foot={(
        <>
          <Button variant="line" type="submit" form="close-form" busy={busy}>Close SOS</Button>
          <Button block onClick={onClose}>Keep it open</Button>
        </>
      )}>
      <form id="close-form" onSubmit={handleSubmit(save)} noValidate>
        <p className="sheet-text">Why are you closing it?</p>
        {reasons.map((r) => (
          <Pick key={r.id} on={reason === r.id} title={r.label} onClick={() => setValue('reason', r.id, { shouldValidate: true })} />
        ))}
        {errors.reason && <p className="field-error">Choose a reason.</p>}
      </form>
    </Sheet>
  );
}

/* ---------- Report as fake: optional reason. "Cancel" is the main button, Report is outlined ---------- */
function FakeSheet({ c, busy, setBusy, onClose, onDone }) {
  const toast = useToast();
  const { register, handleSubmit, formState: { errors } } = useForm();
  async function save(form) {
    setBusy(true);
    try {
      const res = await api(`/cases/${c.id}/flag`, { method: 'POST', body: { reason: form.reason || null } });
      onClose();
      toast.show('Thanks for telling us', 'success', res.message);
      onDone();
    } catch (e) {
      toast.show(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  }
  return (
    <Sheet open sticky onClose={onClose} title="Report as fake?"
      foot={(
        <>
          <Button variant="line" type="submit" form="fake-form" busy={busy}>Report</Button>
          <Button block onClick={onClose}>Cancel</Button>
        </>
      )}>
      <form id="fake-form" onSubmit={handleSubmit(save)} noValidate>
        <p className="sheet-text">Use this if the photo or place looks fake, or it is a copy of another SOS. The admin will check it.</p>
        <Field label="Why? (optional)" error={errors.reason?.message}>
          <input className="input" maxLength={200} placeholder="e.g. Same photo as another SOS" {...register('reason', FLAG_REASON)} />
        </Field>
      </form>
    </Sheet>
  );
}

/* ---------- Admin: remove (soft hide) with a reason. "Keep it" is the main button ---------- */
function RemoveSheet({ c, busy, act, onClose }) {
  const { register, handleSubmit, formState: { errors } } = useForm();
  const save = (form) => act(`/admin/cases/${c.id}/remove`, { method: 'PUT', body: { reason: form.reason } }, 'SOS removed', 'It is hidden from everyone. You can restore it.');
  return (
    <Sheet open sticky onClose={onClose} title="Remove this SOS?"
      foot={(
        <>
          <Button variant="danger" type="submit" form="remove-form" busy={busy}>Remove</Button>
          <Button block onClick={onClose}>Keep it</Button>
        </>
      )}>
      <form id="remove-form" onSubmit={handleSubmit(save)} noValidate>
        <p className="sheet-text">It will be hidden from everyone, and the reporter gets a notice. Nothing is deleted.</p>
        <Field label="Reason" error={errors.reason?.message}>
          <input className="input" maxLength={200} placeholder="e.g. Fake report, same SOS posted twice" {...register('reason', REMOVE_REASON)} />
        </Field>
      </form>
      <Tag tone="grey">{c.code}</Tag>
    </Sheet>
  );
}
