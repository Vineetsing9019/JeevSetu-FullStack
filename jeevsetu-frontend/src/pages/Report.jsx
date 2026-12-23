// Report an animal: 4 short steps, one question per screen: photo -> animal -> problem -> place.
// "Send SOS" calls POST /api/cases with FormData (the photo + the details).
// The step is kept in the address (?step=2), so the phone's back button goes back one step
// instead of leaving the form. X (or Back on step 1) asks "Discard this SOS?" once something is filled in.
import { useEffect, useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { useToast } from '../toast';
import { ANIMALS, PROBLEMS, URGENCY, URGENCY_LIST, animalName, caseTitle } from '../meta';
import { ANIMAL_OTHER, CASE_ADDRESS, CHOOSE, LANDMARK, NOTE, checkPhoto } from '../rules';
import { findAddress, findCity, getBrowserLocation } from '../geo';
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
  const [pt, setPt] = useState(() => ({ lat: viewer.lat, lng: viewer.lng }));
  const [locBusy, setLocBusy] = useState(false);
  const [locMsg, setLocMsg] = useState('');
  const [addrBusy, setAddrBusy] = useState(false);
  const [addrMsg, setAddrMsg] = useState('');
  const [sendErr, setSendErr] = useState('');
  const fileRef = useRef(null);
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
  const takePhoto = () => (cameraWorks() ? setCam(true) : fileRef.current?.click());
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

  const goLive = async () => {
    setLocBusy(true);
    setLocMsg('');
    try {
      const p = await getBrowserLocation();
      setPt({ lat: p.lat, lng: p.lng });
      setLocMsg(`Pin moved to your live location (about ${p.accuracy} m accurate).`);
    } catch (err) {
      setLocMsg(`${err.message} Type the address below instead.`);
    } finally {
      setLocBusy(false);
    }
  };

  // Find the typed address on the map and move the pin there.
  const findTyped = async () => {
    const q = address.trim();
    if (q.length < 3) return;
    setAddrBusy(true);
    setAddrMsg('');
    try {
      const hit = await findAddress(q);
      if (hit) {
        setPt({ lat: hit.lat, lng: hit.lng });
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
    const data = new FormData();
    data.append('animal', form.animal);
    if (form.animal === 'OTHER') data.append('animalOther', form.animalOther);
    data.append('problem', form.problem);
    data.append('urgency', form.urgency);
    if (form.note) data.append('note', form.note);
    if (form.address) data.append('address', form.address);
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
      <input ref={fileRef} type="file" accept="image/*" capture="environment" hidden onChange={onFile} />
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
                <small>or choose one from your gallery</small>
              </button>
            )}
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
            <p className="q-sub">The pin is at your location. Drag it or tap the map, or type the address.</p>
            <PickMap value={pt} onChange={setPt} height={240} />
            <Button variant="text" size="sm" icon="locate" onClick={goLive} disabled={locBusy}>
              {locBusy ? 'Finding you…' : 'Use my live location'}
            </Button>
            {locMsg && <p className="hint">{locMsg}</p>}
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
