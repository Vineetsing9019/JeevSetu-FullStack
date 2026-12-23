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
import { dataUrlToBlob, shrinkImage } from '../photo';
import { PickMap } from '../map';
import { Camera, cameraWorks } from '../camera';
import { AppBar, Body, Button, Field, Foot, Icon, Screen, Sheet, Thumb, UrgencyTag, useTitle } from '../ui';

const TOTAL = 4;
// the fields each step checks before "Next"
const STEP_FIELDS = [[], ['animal', 'animalOther'], ['problem', 'urgency', 'note'], ['address', 'landmark']];

export default function Report() {
  useTitle('Report an animal');
  const { user } = useAuth();
  const { viewer } = useViewer();
  const toast = useToast();
  const nav = useNavigate();
  const [params, setParams] = useSearchParams();
  // ?step=1 .. ?step=4 in the address; inside the code the steps are 0 .. 3
  const step = Math.min(Math.max(Number(params.get('step') || 1), 1), TOTAL) - 1;
  const [discardOpen, setDiscardOpen] = useState(false);
  const urgRef = useRef(null);
  const [photo, setPhoto] = useState(null); // { blob, url } of the small JPEG
  const [photoErr, setPhotoErr] = useState('');
  // The pin starts at the saved place, and moves to the real GPS spot as soon as the phone finds it.
  const [pt, setPt] = useState(() => ({ lat: viewer.lat, lng: viewer.lng }));
  // gps.state: "finding" -> "live" (found, with accuracy in metres) or "failed"; "moved" = the person moved the pin
  const [gps, setGps] = useState({ state: 'finding', accuracy: null });
  const movedByHand = useRef(false);
  const [addrBusy, setAddrBusy] = useState(false);
  const [addrMsg, setAddrMsg] = useState('');
  // the real street address under the pin (looked up a moment after the pin stops moving); null while unknown
  const [pinPlace, setPinPlace] = useState(null);
  const [pinLooking, setPinLooking] = useState(false);
  const [sendErr, setSendErr] = useState('');
  const fileRef = useRef(null);   // gallery: no "capture", so the phone opens the gallery
  const cameraRef = useRef(null); // camera: capture="environment" opens the back camera
  const [cam, setCam] = useState(false);

  const { register, handleSubmit, trigger, watch, setValue, getValues, formState: { errors, isSubmitting } } = useForm({
    defaultValues: { animal: '', animalOther: '', problem: '', urgency: '', note: '', address: '', landmark: '' },
  });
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

  // After a page refresh the answers are gone. If the address says step 3 but no animal is chosen, start again at step 1.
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
  const cancel = () => (filledIn ? setDiscardOpen(true) : nav('/'));
  const back = () => {
    if (step > 0 && window.history.state?.idx > 0) nav(-1);   // one step back (the step before is in the history)
    else if (step > 0) setParams(step === 1 ? {} : { step: String(step) }, { replace: true });
    else if (filledIn) setDiscardOpen(true);
    else leaveNow();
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
    setGps({ state: 'finding', accuracy: null });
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

  // Pin moved -> look up its address 1 s after it stops (OpenStreetMap allows 1 lookup per second; answers are cached)
  useEffect(() => {
    if (pt.lat == null || pt.lng == null) return undefined;
    let gone = false;
    setPinLooking(true);
    const t = setTimeout(async () => {
      const place = await findPlace(pt.lat, pt.lng);
      if (!gone) {
        setPinPlace(place);
        setPinLooking(false);
      }
    }, 1000);
    return () => { gone = true; clearTimeout(t); };
  }, [pt.lat, pt.lng]);

  // dragging the pin or tapping the map
  const movePin = (p) => {
    movedByHand.current = true;
    setPt(p);
    setGps({ state: 'moved', accuracy: null });
  };

  // the line under the map: says honestly where the pin is
  const savedName = viewer.real ? 'the last place your phone found' : viewer.name;
  let gpsText = '';
  if (gps.state === 'finding') gpsText = 'Finding your location…';
  if (gps.state === 'live') {
    gpsText = gps.accuracy > 500
      ? `Rough location only (±${(gps.accuracy / 1000).toFixed(1)} km). Drag the pin to the exact spot.`
      : `Your location (±${gps.accuracy} m)`;
  }
  if (gps.state === 'moved') gpsText = 'Pin placed by you';
  if (gps.state === 'failed') gpsText = `Couldn’t get GPS — drag the pin or tap Use my location. For now the pin is at your saved place: ${savedName}.`;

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

  async function send(form) {
    setSendErr('');
    if (pt.lat == null || pt.lng == null) {
      setSendErr('Pick the place on the map.');
      return;
    }
    // the city of the pin (free OpenStreetMap lookup); if that fails, the user's own city
    const city = (await findCity(pt.lat, pt.lng)) || user.city || '';
    // no typed address -> send the address the map found under the pin
    const sendAddress = (form.address || '').trim() || pinPlace?.full || '';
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
      nav(`/sent/${res.case.id}`, { replace: true, state: { sent: res.case, alerted: res.alerted } });
    } catch (e) {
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
        onShot={(url) => { keepPhoto(dataUrlToBlob(url)); setCam(false); }} />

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
            <PickMap value={pt} onChange={movePin} height={240} accuracy={gps.state === 'live' ? gps.accuracy : null} />
            <p className="pin-addr" role="status">
              <Icon name="pin" size={16} />
              <span>{pinLooking && !pinPlace ? 'Finding the address…' : (pinPlace?.full || 'Address not found. Type it below.')}</span>
            </p>
            <p className={`gps-line gps-${gps.state === 'live' && gps.accuracy > 500 ? 'rough' : gps.state}`} role="status">
              {gps.state === 'finding' && <span className="spinner-border spinner-border-sm" aria-hidden="true" />}
              {gpsText}
            </p>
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
            <Button variant="line" onClick={() => { setDiscardOpen(false); nav('/', { replace: true }); }}>Discard</Button>
            <Button block onClick={() => setDiscardOpen(false)}>Keep going</Button>
          </>
        )}>
        <p className="sheet-text">The photo and answers you gave will be lost.</p>
      </Sheet>
    </Screen>
  );
}
