// "SOS sent!" screen, like "Order placed". Shows the case code (JS-1042) and how many people got an alert.
import { useEffect, useState } from 'react';
import { Link, Navigate, useLocation, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../auth';
import { api } from '../api';
import { caseTitle, placeText } from '../meta';
import { sosShare } from '../whatsapp';
import { Body, Button, Foot, Icon, Loading, Screen, Thumb, Tracker, WaButton, useTitle } from '../ui';

export default function Sent() {
  useTitle('SOS sent');
  const { id } = useParams();
  const { state } = useLocation();
  const nav = useNavigate();
  const { user } = useAuth();
  // right after sending, the case comes with the page; after a refresh it is loaded again
  const [c, setC] = useState(state?.sent || null);
  const alerted = state?.alerted;

  useEffect(() => {
    if (!c) {
      api('/cases/' + id).then((d) => setC(d.case)).catch(() => nav('/mine', { replace: true }));
    }
  }, [c, id, nav]);

  if (!c) return <Screen><Body><Loading /></Body></Screen>;
  // "SOS sent!" is only true for the person who sent it: anyone else gets the SOS page
  if (c.reporter && user && c.reporter.id !== user.id) return <Navigate to={`/case/${c.id}`} replace />;

  return (
    <Screen className="sent">
      <Body className="pad">
        <div className="sent-check"><Icon name="check" size={46} stroke={3} /></div>
        <h1 className="sent-title">SOS sent!</h1>
        <p className="sent-code">SOS number <b>{c.code}</b></p>
        <p className="sent-sub">
          {alerted > 0
            ? `We alerted ${alerted} ${alerted === 1 ? 'person' : 'people'} within 10 km. `
            : 'Your SOS is live for everyone nearby. '}
          We'll tell you when someone is going.
        </p>
        <div className="box">
          <div className="summary flat">
            <Thumb c={c} size={44} round={10} />
            <span><b>{caseTitle(c)}</b><small>{placeText(c)}</small></span>
          </div>
          <Tracker status={c.status} />
        </div>
        {state?.similarId && (
          <p className="notice-line sent-similar">
            Someone reported the same kind of animal at this spot a little earlier. <Link to={`/case/${state.similarId}`}>See that SOS</Link>. If it is the same animal, you can close yours from its page.
          </p>
        )}
        {sosShare(c) && <p className="sent-note sent-next"><b>Next:</b> send it to your society, college or animal-lovers WhatsApp group. More people see it, help comes faster.</p>}
        <p className="sent-note">You can leave now. Open it anytime from <b>My SOS</b> to add an update or close it.</p>
      </Body>
      <Foot>
        <div className="stack">
          <Button block onClick={() => nav(`/case/${c.id}`, { replace: true })}>Track this SOS</Button>
          <WaButton block href={sosShare(c)}>Send to a WhatsApp group</WaButton>
          <Button variant="text" block onClick={() => nav('/', { replace: true })}>Back to home</Button>
        </div>
      </Foot>
    </Screen>
  );
}
