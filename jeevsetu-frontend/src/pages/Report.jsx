// Report an animal: 4 short steps, one question per screen: photo -> animal -> problem -> place.
// "Send SOS" calls POST /api/cases with FormData (the photo + the details).
// The step is kept in the address (?step=2), so the phone's back button goes back one step
// instead of leaving the form. X (or Back on step 1) asks "Discard this SOS?" once something is filled in.
import { useCallback, useEffect, useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { useToast } from '../toast';
import { ANIMALS, PROBLEMS, URGENCY, URGENCY_LIST, animalName, caseTitle } from '../meta';
import { ANIMAL_OTHER, CASE_ADDRESS, CHOOSE, LANDMARK, NOTE, checkPhoto } from '../rules';
import { findAddress, findCity, findPlace, getBrowserLocation } from '../geo';
import { dataUrlToBlob, fitPhoto, shrinkImage } from '../photo';
import { PickMap } from '../map';
import { Camera, cameraWorks } from '../camera';
import { AppBar, Body, Button, Field, Foot, Icon, Screen, Sheet, Thumb, UrgencyTag, useTitle, whenLayersClosed } from '../ui';

const TOTAL = 4;

// A refresh (or the phone closing the tab for a moment) must not throw the SOS away. The answers, a pin
// the person placed and the small photo are kept in this tab's sessionStorage until the SOS is sent or discarded.
const DRAFT_KEY = 'js-report-draft';
const EMPTY = { animal: '', animalOther: '', problem: '', urgency: '', note: '', address: '', landmark: '' };
const DRAFT_MINUTES = 30; // an older draft is about another animal at another place: start fresh
function readDraft() {
  try {
    const d = JSON.parse(sessionStorage.getItem(DRAFT_KEY)) || {};
    return d.at && Date.now() - d.at < DRAFT_MINUTES * 60000 ? d : {};
  } catch {
    return {};
  }
}
function writeDraft(part) {
  try {
    sessionStorage.setItem(DRAFT_KEY, JSON.stringify({ ...readDraft(), ...part, at: Date.now() }));
  } catch {
    // storage is full (a big photo): the answers were saved by an earlier, smaller write
  }
}
const clearDraft = () => sessionStorage.removeItem(DRAFT_KEY);
function blobToDataUrl(blob) {
  return new Promise((resolve) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => resolve(null);
    reader.readAsDataURL(blob);
  });
}
// After a Send that got no answer: is there an SOS of mine from the last 3 minutes with the same animal,
// problem and spot (within about 30 m)? Then it was saved. null when there is none or we cannot tell.
async function sentAlready(form, pt) {
  try {
    const mine = await api('/cases/my');
    return mine.find((c) => c.animal === form.animal && c.problem === form.problem
      && Date.now() - new Date(c.createdAt).getTime() < 180000
      && Math.abs(c.latitude - pt.lat) < 0.0003 && Math.abs(c.longitude - pt.lng) < 0.0003) || null;
  } catch {
    return null;
  }
}
// the fields each step checks before "Next"
const STEP_FIELDS = [[], ['animal', 'animalOther'], ['problem', 'urgency', 'note'], ['address', 'landmark']];

export default function Report() {
  useTitle('Report an animal');
  const { user } = useAuth();
  const { viewer, knowsPlace } = useViewer();
  const [saved] = useState(readDraft); // what a refresh left behind (empty on a fresh start)
  const toast = useToast();
  const nav = useNavigate();
  const [params, setParams] = useSearchParams();
  // ?step=1 .. ?step=4 in the address; inside the code the steps are 0 .. 3
  const step = Math.min(Math.max(Number(params.get('step') || 1), 1), TOTAL) - 1;
  const [discardOpen, setDiscardOpen] = useState(false);
  const urgRef = useRef(null);
  // { blob, url } of the small JPEG (after a refresh: made again from the saved copy)
  const [photo, setPhoto] = useState(() => {
    if (!saved.photo) return null;
    try {
      const blob = dataUrlToBlob(saved.photo);
      return { blob, url: URL.createObjectURL(blob) };
    } catch {
      return null;
    }
  });
  const [photoErr, setPhotoErr] = useState('');
  // The pin starts at the saved place, and moves to the real GPS spot as soon as the phone finds it.
  // (After a refresh: back at the pin the person had placed.)
  const [pt, setPt] = useState(() => saved.pin || { lat: viewer.lat, lng: viewer.lng });
  // gps.state: "finding" -> "live" (found, with accuracy in metres) or "failed"; "moved" = the person moved the pin
  const [gps, setGps] = useState({ state: saved.pin ? 'moved' : 'finding', accuracy: null });
  const movedByHand = useRef(!!saved.pin);
  const mapRef = useRef(null);
  const [addrBusy, setAddrBusy] = useState(false);
  const [addrMsg, setAddrMsg] = useState('');
  // the real street address under the pin (looked up a moment after the pin stops moving); null while unknown
  const [pinPlace, setPinPlace] = useState(null);
  const [pinLooking, setPinLooking] = useState(false);
  const [sendErr, setSendErr] = useState('');
  const [pinErr, setPinErr] = useState(''); // "the pin is not a real spot yet": shown right under the map
  const fileRef = useRef(null);   // gallery: no "capture", so the phone opens the gallery
  const cameraRef = useRef(null); // camera: capture="environment" opens the back camera
  const [cam, setCam] = useState(false);

  const { register, handleSubmit, trigger, watch, setValue, getValues, formState: { errors, isSubmitting } } = useForm({
    defaultValues: { ...EMPTY, ...saved.form },
  });
  // keep the answers as they are given
  useEffect(() => {
    const sub = watch((values) => writeDraft({ form: values }));
    return () => sub.unsubscribe();
  }, [watch]);
  // register the picks (tiles and lists) so the rules run on them too
  useEffect(() => {
    register('animal', CHOOSE);
    register('problem', CHOOSE);
    register('urgency', CHOOSE);
  }, [register]);
  const animalId = watch('animal');
  const problemId = watch('problem');
  const urgency = watch('urgency');
  const address = watch('address');
  const isOther = animalId === 'OTHER';
  const draft = { animal: animalId || 'OTHER', animalOther: isOther ? watch('animalOther') : '', problem: problemId };

  // free the photo preview when leaving the page
  useEffect(() => () => { if (photo) URL.revokeObjectURL(photo.url); }, [photo]);

  // The address says step 3 but no animal is chosen (an old link, or a refresh after the draft was cleared): start again at step 1.
  useEffect(() => {
    const needAnimal = step >= 2 && !getValues('animal');
    const needProblem = step >= 3 && !getValues('problem');
    if (needAnimal || needProblem) setParams({}, { replace: true });
  }, [step, getValues, setParams]);

  // After a problem is picked, scroll so "How urgent is it?" (already set by the problem) can be seen
  useEffect(() => {
    if (problemId && urgRef.current) urgRef.current.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, [problemId]);

  // "Next" adds a new entry to the browser history, so the back button goes to the step before
  const goStep = (n) => setParams(n === 0 ? {} : { step: String(n + 1) });
  const filledIn = !!photo || !!animalId || !!problemId;
  const leaveNow = () => (window.history.state?.idx > 0 ? nav(-1) : nav('/'));
  // Leave the wizard for good (SOS sent, or discarded). Each "Next" added a history entry, so we first
  // go back over them and then swap the first Report entry for the new page. The phone's Back button
  // then goes Home, not through empty Report steps.
  const leave = (to, state) => {
    clearDraft();
    if (!step || !(window.history.state?.idx >= step)) {
      nav(to, { replace: true, state });
      return;
    }
    window.addEventListener('popstate', () => nav(to, { replace: true, state }), { once: true });
    nav(-step);
  };
  const cancel = () => (filledIn ? setDiscardOpen(true) : leave('/'));
  const back = () => {
    if (step > 0 && window.history.state?.idx > 0) nav(-1);   // one step back (the step before is in the history)
    else if (step > 0) setParams(step === 1 ? {} : { step: String(step) }, { replace: true });
    else if (filledIn) setDiscardOpen(true);
    else { clearDraft(); leaveNow(); }
  };
  const next = async () => {
    if (await trigger(STEP_FIELDS[step])) goStep(step + 1);
  };

  // Laptop / localhost: open our own camera view. Phone on plain http: the phone's camera app opens instead.
  const takePhoto = () => (cameraWorks() ? setCam(true) : cameraRef.current?.click());
  const fromGallery = () => {
    setCam(false);
    fileRef.current?.click();
  };
  const keepPhoto = (blob) => {
    const problemText = checkPhoto(blob);
    if (problemText) {
      setPhotoErr(problemText);
      return;
    }
    setPhoto({ blob, url: URL.createObjectURL(blob) });
    setPhotoErr('');
    blobToDataUrl(blob).then((url) => url && writeDraft({ photo: url }));
  };
  const onFile = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      keepPhoto(await shrinkImage(file));
    } catch {
      setPhotoErr('Photo must be a JPG, PNG or WEBP image.');
    }
  };

  // Ask the phone for its GPS position (high accuracy, wait at most 10 s) and put the pin there.
  // fromButton = the person tapped "Use my location", so the pin moves even if they dragged it before.
  const findMe = useCallback(async (fromButton) => {
    if (fromButton || !movedByHand.current) setGps({ state: 'finding', accuracy: null });
    try {
      const p = await getBrowserLocation(10000);
      if (fromButton || !movedByHand.current) {
        movedByHand.current = false;
        setPt({ lat: p.lat, lng: p.lng });
        setGps({ state: 'live', accuracy: p.accuracy });
      } else {
        setGps({ state: 'moved', accuracy: null });
      }
    } catch {
      setGps({ state: movedByHand.current ? 'moved' : 'failed', accuracy: null });
    }
  }, []);

  // as soon as the page opens (step 1), so the GPS is ready by the "Where is it?" step
  useEffect(() => { findMe(false); }, [findMe]);

  // Pin moved -> look up its address 1 s after it stops (OpenStreetMap allows 1 lookup per second; answers are cached).
  // Only on the "Where is it?" step, so opening the form does not send lookups nobody sees.
  // The old address is cleared at once: the line under the map never shows the street of the previous spot.
  useEffect(() => {
    if (step !== 3 || pt.lat == null || pt.lng == null) return undefined;
    let gone = false;
    setPinPlace(null);
    setPinLooking(true);
    const t = setTimeout(async () => {
      const place = await findPlace(pt.lat, pt.lng);
      if (!gone) {
        setPinPlace(place);
        setPinLooking(false);
      }
    }, 1000);
    return () => { gone = true; clearTimeout(t); };
  }, [step, pt.lat, pt.lng]);

  // dragging the pin or tapping the map
  const movePin = (p) => {
    movedByHand.current = true;
    setPt(p);
    setGps({ state: 'moved', accuracy: null });
    setSendErr('');
    writeDraft({ pin: p });
  };

  // the line under the map: says honestly where the pin is
  const savedName = viewer.real || viewer.last ? 'the last place your phone found' : viewer.name;
  let gpsText = '';
  if (gps.state === 'finding') gpsText = 'Finding your location…';
  if (gps.state === 'live') {
    gpsText = gps.accuracy > 500
      ? `Rough location only (±${(gps.accuracy / 1000).toFixed(1)} km). Drag the pin to the exact spot.`
      : `Your location (±${gps.accuracy} m)`;
  }
  if (gps.state === 'moved') gpsText = 'Pin placed by you';
  if (gps.state === 'failed') {
    // "your saved place" only when the person really chose one; else say plainly that it is a default
    const where = knowsPlace ? `your saved place: ${savedName}` : `${viewer.name}, only a starting point`;
    gpsText = `We could not find your location. Move the red pin to where the animal is, or tap Use my location. For now the pin is at ${where}.`;
  }

  // Find the typed address on the map and move the pin there.
  const findTyped = async () => {
    const q = address.trim();
    if (q.length < 3) return;
    setAddrBusy(true);
    setAddrMsg('');
    try {
      const hit = await findAddress(q);
      if (hit) {
        movedByHand.current = true;
        setPt({ lat: hit.lat, lng: hit.lng });
        setGps({ state: 'moved', accuracy: null });
        setSendErr('');
        writeDraft({ pin: { lat: hit.lat, lng: hit.lng } });
        setAddrMsg('Pin moved to this address. Drag it if it is not exactly right.');
      } else {
        setAddrMsg('Could not find this on the map. Drag the pin to the right place. Your typed address will still be sent.');
      }
    } catch {
      setAddrMsg('No internet for the map search. Drag the pin instead. Your typed address will still be sent.');
    } finally {
      setAddrBusy(false);
    }
  };

  // the pin became a real spot (GPS found, or placed by hand): the warning goes
  useEffect(() => {
    if (gps.state === 'live' || gps.state === 'moved') setPinErr('');
  }, [gps.state]);

  async function send(form) {
    setSendErr('');
    setPinErr('');
    if (pt.lat == null || pt.lng == null) {
      setSendErr('Pick the place on the map.');
      return;
    }
    // The pin decides who is alerted and where helpers go, so it must be a real spot: the phone's GPS
    // ("live") or a pin the person placed ("moved": dragged, tapped, or Find on map). Never the starting place.
    if (gps.state !== 'live' && gps.state !== 'moved') {
      setPinErr(gps.state === 'finding'
        ? 'Still finding your location… Wait a moment, or move the pin to where the animal is.'
        : 'Not sent yet: move the pin to where the animal is, or tap Use my location.');
      mapRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      return;
    }
    // The address of THIS pin, asked now (a saved answer when the line under the map already shows it).
    // If the lookup fails the address stays empty: better than the street of another spot.
    // Sending never waits long for it: after 2.5 s the SOS goes without the looked-up address.
    const soon = (promise) => Promise.race([promise, new Promise((res) => setTimeout(() => res(null), 2500))]);
    const place = await soon(findPlace(pt.lat, pt.lng));
    // the city of the pin; if that is unknown, the user's own city
    // (findCity reads the answer findPlace just saved, so it asks nothing new)
    const city = (place ? await soon(findCity(pt.lat, pt.lng)) : '') || user.city || '';
    const sendAddress = (form.address || '').trim() || place?.full || '';
    const data = new FormData();
    data.append('animal', form.animal);
    if (form.animal === 'OTHER') data.append('animalOther', form.animalOther);
    data.append('problem', form.problem);
    data.append('urgency', form.urgency);
    if (form.note) data.append('note', form.note);
    if (sendAddress) data.append('address', sendAddress);
    if (form.landmark) data.append('landmark', form.landmark);
    if (city) data.append('city', city);
    data.append('latitude', pt.lat);
    data.append('longitude', pt.lng);
    if (photo) data.append('photo', photo.blob, 'animal.jpg');
    try {
      const res = await api('/cases', { method: 'POST', body: data });
      leave(`/sent/${res.case.id}`, { sent: res.case, alerted: res.alerted, similarId: res.similarId });
    } catch (e) {
      // No answer at all (the connection dropped, or the server was too slow): the SOS may still have been
      // saved. Look in "my SOS" before showing an error, so a second tap never makes a second SOS.
      const saved = e.status ? null : await sentAlready(form, pt);
      if (saved) {
        leave(`/sent/${saved.id}`, { sent: saved });
        return;
      }
      setSendErr(e.message);
      toast.show('SOS not sent', 'danger', e.message);
    }
  }

  return (
    <Screen className="wizard">
      <AppBar title="Report an animal" sub={`Step ${step + 1} of ${TOTAL}`} onBack={back}
        right={<button type="button" className="icon-btn" aria-label="Cancel" onClick={cancel}><Icon name="close" /></button>} />
      <div className="wiz-progress" aria-hidden="true"><span style={{ width: `${((step + 1) / TOTAL) * 100}%` }} /></div>
      <input ref={fileRef} type="file" accept="image/*" hidden onChange={onFile} />
      <input ref={cameraRef} type="file" accept="image/*" capture="environment" hidden onChange={onFile} />
      <Camera open={cam} onClose={() => setCam(false)} onGallery={fromGallery}
        onShot={(url) => { fitPhoto(dataUrlToBlob(url)).then(keepPhoto).catch(() => setPhotoErr('Could not use this photo. Please try again.')); setCam(false); }} />

      <Body className="pad">
        {step === 0 && (
          <>
            <h2 className="q">Take a photo of the animal</h2>
            <p className="q-sub">A photo helps people find it. You can skip this if you can't take one.</p>
            {photo ? (
              <div className="photo-preview">
                <img src={photo.url} alt="Your photo of the animal" />
                <Button variant="line" size="sm" icon="camera" onClick={takePhoto}>Take again</Button>
              </div>
            ) : (
              <button type="button" className="photo-drop" onClick={takePhoto}>
                <span className="photo-drop-icon"><Icon name="camera" size={34} /></span>
                <b>Tap to take a photo</b>
              </button>
            )}
            <Button variant="text" size="sm" icon="plus" onClick={fromGallery}>Choose from gallery</Button>
            {photoErr && <p className="form-error">{photoErr}</p>}
          </>
        )}

        {step === 1 && (
          <>
            <h2 className="q">Which animal is it?</h2>
            <div className="tile-grid">
              {ANIMALS.map((a) => (
                <button key={a.id} type="button" className={`tile${animalId === a.id ? ' on' : ''}`}
                  aria-pressed={animalId === a.id} onClick={() => setValue('animal', a.id, { shouldValidate: true })}>
                  <span className="tile-emoji" style={{ background: `linear-gradient(135deg, ${a.bg[0]}, ${a.bg[1]})` }}>{a.emoji}</span>
                  <span>{a.label}</span>
                </button>
              ))}
            </div>
            {errors.animal && <p className="field-error">Choose the animal.</p>}
            {isOther && (
              <Field label="Type the animal’s name" error={errors.animalOther?.message}>
                <input className="input" autoFocus maxLength={40} placeholder="e.g. Snake, Donkey, Pig, Tortoise"
                  {...register('animalOther', {
                    // the name is only needed when "Other" is picked
                    validate: (v) => getValues('animal') !== 'OTHER' || ANIMAL_OTHER.pattern.value.test((v || '').trim()) || ANIMAL_OTHER.pattern.message,
                    setValueAs: ANIMAL_OTHER.setValueAs,
                  })} />
              </Field>
            )}
          </>
        )}

        {step === 2 && (
          <>
            <h2 className="q">What is wrong with the {animalName(draft).toLowerCase()}?</h2>
            <div className="choice-list">
              {PROBLEMS.map((p) => (
                <button key={p.id} type="button" className={`pick${problemId === p.id ? ' on' : ''}`}
                  aria-pressed={problemId === p.id}
                  onClick={() => {
                    setValue('problem', p.id, { shouldValidate: true });
                    setValue('urgency', p.urgency, { shouldValidate: true }); // the problem suggests the urgency
                  }}>
                  <span className="pick-icon emoji">{p.emoji}</span>
                  <span className="pick-main"><b>{p.label}</b></span>
                  <span className="radio" />
                </button>
              ))}
            </div>
            {errors.problem && <p className="field-error">Choose what is wrong.</p>}
            {problemId && (
              <div className="urg-choose" ref={urgRef}>
                <h3 className="urg-q">How urgent is it?</h3>
                {URGENCY_LIST.map((id) => {
                  const u = URGENCY[id];
                  return (
                    <button key={id} type="button" className={`urg-opt urg-${id.toLowerCase()}${urgency === id ? ' on' : ''}`}
                      aria-pressed={urgency === id} onClick={() => setValue('urgency', id, { shouldValidate: true })}>
                      <span className="urg-emoji">{u.emoji}</span>
                      <span className="pick-main"><b>{u.label}</b><small>{u.hint}</small></span>
                      <span className="radio" />
                    </button>
                  );
                })}
              </div>
            )}
            <Field label="Anything else? (optional)" error={errors.note?.message}>
              <textarea className="input" rows={2} maxLength={300} placeholder="e.g. Lying near the exit, not getting up" {...register('note', NOTE)} />
            </Field>
          </>
        )}

        {step === 3 && (
          <>
            <h2 className="q">Where is it?</h2>
            <p className="q-sub">Drag the pin or tap the map to the exact spot, or type the address.</p>
            <div ref={mapRef}>
              <PickMap value={pt} onChange={movePin} height={240} accuracy={gps.state === 'live' ? gps.accuracy : null} />
            </div>
            <p className="pin-addr" role="status">
              <Icon name="pin" size={16} />
              <span>{pinLooking && !pinPlace ? 'Finding the address…' : (pinPlace?.full || 'Address not found. Type it below.')}</span>
            </p>
            <p className={`gps-line gps-${gps.state === 'live' && gps.accuracy > 500 ? 'rough' : gps.state}`} role="status">
              {gps.state === 'finding' && <span className="spinner-border spinner-border-sm" aria-hidden="true" />}
              {gpsText}
            </p>
            {pinErr && <p className="form-error" role="alert">{pinErr}</p>}
            <Button variant="line" size="sm" icon="locate" onClick={() => findMe(true)} disabled={gps.state === 'finding'}>
              {gps.state === 'finding' ? 'Finding you…' : 'Use my location'}
            </Button>
            <Field label="Address (optional)" error={errors.address?.message}>
              <textarea className="input" rows={2} maxLength={200} placeholder="e.g. Station Road, Badlapur East"
                {...register('address', { ...CASE_ADDRESS, onChange: () => setAddrMsg('') })} />
            </Field>
            {address.trim().length >= 3 && (
              <Button variant="line" size="sm" icon="pin" onClick={findTyped} disabled={addrBusy}>
                {addrBusy ? 'Finding…' : 'Find on map'}
              </Button>
            )}
            {addrMsg && <p className="hint">{addrMsg}</p>}
            {!address.trim() && pinPlace?.full && <p className="hint">If you leave it empty, the address above is sent with the SOS.</p>}
            <Field label="Landmark (optional)" error={errors.landmark?.message}>
              <input className="input" maxLength={80} placeholder="e.g. near the bus stop" {...register('landmark', LANDMARK)} />
            </Field>
            <div className="summary">
              <Thumb c={draft} src={photo?.url} size={44} round={10} />
              <span><b>{caseTitle(draft)}</b><UrgencyTag urgency={urgency} /></span>
            </div>
            {sendErr && <p className="form-error mt-3" role="alert">{sendErr}</p>}
          </>
        )}
      </Body>

      <Foot>
        {step === 0 && !photo && (
          <>
            <Button variant="line" onClick={() => goStep(1)}>Skip</Button>
            <Button block icon="camera" onClick={takePhoto}>Take photo</Button>
          </>
        )}
        {step === 0 && photo && <Button block onClick={() => goStep(1)}>Next</Button>}
        {(step === 1 || step === 2) && <Button block onClick={next}>Next</Button>}
        {step === 3 && (
          <Button variant="sos" block busy={isSubmitting} onClick={async () => { if (await trigger(STEP_FIELDS[3])) handleSubmit(send)(); }}>
            {isSubmitting ? 'Sending SOS…' : '🆘 Send SOS'}
          </Button>
        )}
      </Foot>

      {/* "Keep going" is the main button; Discard is outlined */}
      <Sheet open={discardOpen} onClose={() => setDiscardOpen(false)} title="Discard this SOS?"
        foot={(
          <>
            {/* the sheet closes first (its own Back step goes), then the wizard's steps are taken out of the history */}
            <Button variant="line" onClick={() => { setDiscardOpen(false); whenLayersClosed(() => leave('/')); }}>Discard</Button>
            <Button block onClick={() => setDiscardOpen(false)}>Keep going</Button>
          </>
        )}>
        <p className="sheet-text">The photo and answers you gave will be lost.</p>
      </Sheet>
    </Screen>
  );
}
