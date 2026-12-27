// Quick check guide: 3 yes/no questions -> general tips + the 3 nearest clinics + helplines.
// The questions and tips are in the browser only; clinics and helplines come from the API.
import { useEffect, useState } from 'react';
import { Link, useNavigate, useNavigationType } from 'react-router-dom';
import { api, query } from '../api';
import { rememberPage, useAuth } from '../auth';
import { useViewer } from '../location';
import { ALWAYS_TIPS, CLINIC_TYPES, FIRST_AID, HELPLINE_ICON, SAFE_FIRST, VET_LINE, isDemoPhone } from '../meta';
import { fmtKm } from '../geo';
import { AppBar, Body, Button, Foot, LinkButton, Loading, Pick, Screen, useTitle } from '../ui';

const KEEP = 'js-quick-check';
const QUESTIONS = [
  { id: 'bleeding', text: 'Is it bleeding?' },
  { id: 'moves', text: 'Can it move or walk?' },
  { id: 'danger', text: 'Is it on a road or in danger?' },
];

// Which tips to show for the answers
function tipsFor(a) {
  const tips = [];
  if (a.danger) tips.push(...SAFE_FIRST.slice(0, 3));
  if (a.bleeding) tips.push(...FIRST_AID.BLEEDING);
  if (!a.moves) tips.push(...FIRST_AID.CANT_WALK);
  if (!a.bleeding && a.moves) tips.push(...FIRST_AID.WEAK);
  tips.push(...ALWAYS_TIPS, VET_LINE);
  return [...new Set(tips)];
}

export default function QuickCheck() {
  useTitle('What should I do?');
  const { user } = useAuth();
  const nav = useNavigate();
  // The step and the answers are kept for this tab, so opening a clinic from the result and pressing Back
  // shows the result again, not question 1. Opening the guide fresh starts at question 1.
  const cameBack = useNavigationType() === 'POP';
  const [kept] = useState(() => {
    try {
      return (cameBack && JSON.parse(sessionStorage.getItem(KEEP))) || {};
    } catch {
      return {};
    }
  });
  const [step, setStep] = useState(kept.step || 0);
  const [answers, setAnswers] = useState(kept.answers || {});
  useEffect(() => {
    try {
      sessionStorage.setItem(KEEP, JSON.stringify({ step, answers }));
    } catch {
      // storage is off: the guide just starts again
    }
  }, [step, answers]);
  const done = step === QUESTIONS.length;
  const q = QUESTIONS[step];
  const urgent = answers.bleeding || answers.moves === false || answers.danger;

  // on question 1 leave the guide; opened from a link with nothing behind it, go to the Help page
  const leave = () => (window.history.state?.idx > 0 ? nav(-1) : nav('/help'));
  const back = () => (step === 0 ? leave() : setStep(step - 1));

  return (
    <Screen className="wizard">
      <AppBar title="What should I do?" sub={done ? 'Your result' : `Question ${step + 1} of ${QUESTIONS.length}`} onBack={back} />
      <div className="wiz-progress" aria-hidden="true"><span style={{ width: `${(Math.min(step + 1, 3) / 3) * 100}%` }} /></div>
      <Body className="pad">
        {!done && (
          <>
            <h2 className="q">{q.text}</h2>
            <p className="q-sub">Look from a safe distance before you go close.</p>
            <Pick on={answers[q.id] === true} icon="👍" title="Yes" onClick={() => setAnswers({ ...answers, [q.id]: true })} />
            <Pick on={answers[q.id] === false} icon="👎" title="No" onClick={() => setAnswers({ ...answers, [q.id]: false })} />
          </>
        )}
        {done && <Result answers={answers} urgent={urgent} />}
      </Body>
      <Foot>
        {!done && <Button block disabled={answers[q.id] === undefined} onClick={() => setStep(step + 1)}>Next</Button>}
        {done && <Button variant={urgent ? 'sos' : 'primary'} block onClick={() => { if (!user) rememberPage('/report'); nav(user ? '/report' : '/login'); }}>🆘 Send an SOS</Button>}
      </Foot>
    </Screen>
  );
}

function Result({ answers, urgent }) {
  const { user } = useAuth();
  const { viewer } = useViewer();
  const [clinics, setClinics] = useState(null);
  const [helplines, setHelplines] = useState([]);

  useEffect(() => {
    api('/clinics' + query({ lat: viewer.lat, lng: viewer.lng })).then((l) => setClinics(l.slice(0, 3))).catch(() => setClinics([]));
    api('/helplines' + query({ city: user?.city })).then(setHelplines).catch(() => setHelplines([]));
  }, [viewer.lat, viewer.lng, user?.city]);

  return (
    <>
      <h2 className="q">{urgent ? 'This looks urgent' : 'Keep an eye on it'}</h2>
      <p className="q-sub">{urgent ? 'Send an SOS so people nearby can help, and call a clinic.' : 'It may not be in danger, but it still needs care today.'}</p>
      <section className="box flush">
        <h3 className="box-title">What to do now</h3>
        <ul className="tips">{tipsFor(answers).map((t) => <li key={t}>{t}</li>)}</ul>
      </section>

      <p className="group-label flush">Nearest vet clinics</p>
      {!clinics ? <Loading kind="rows" rows={3} /> : (
        <div className="group flush">
          {clinics.map((k) => (
            <Link key={k.id} className="lrow" to={`/clinics/${k.id}`}>
              <span className="row-main"><b>{k.name}</b><small>{CLINIC_TYPES[k.type]}{k.open24h ? ' · Open 24x7' : ''}</small></span>
              <span className="row-value">{fmtKm(k.distanceKm)}</span>
            </Link>
          ))}
        </div>
      )}

      <p className="group-label flush">Helplines</p>
      <div className="group flush">
        {helplines.slice(0, 4).map((h) => (
          <div key={h.id} className="lrow">
            <span className="row-icon">{HELPLINE_ICON[h.kind] || '📞'}</span>
            <span className="row-main"><b>{h.name}</b><small>{isDemoPhone(h) ? `${h.phone} · Demo number` : h.phone}</small></span>
            {!isDemoPhone(h) && <LinkButton size="sm" icon="phone" href={`tel:${h.phone}`}>Call</LinkButton>}
          </div>
        ))}
        <Link className="lrow" to="/helplines"><span className="row-main"><b>See all helplines</b></span></Link>
      </div>
    </>
  );
}
