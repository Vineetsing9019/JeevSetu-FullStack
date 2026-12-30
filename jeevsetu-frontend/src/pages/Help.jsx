// How the app works + general first aid for each problem. Main button: the quick check guide.
import { useNavigate } from 'react-router-dom';
import { ALWAYS_TIPS, FIRST_AID, PROBLEMS, SAFE_FIRST, VET_LINE, WILD_TEXT } from '../meta';
import { adminChat, appShareLink, shareApp } from '../whatsapp';
import { AppBar, Body, Button, Fold, Foot, Row, Screen, useTitle } from '../ui';

const HOW = [
  ['📷', 'Report', 'Take a photo. Your location is added for you.'],
  ['📣', 'People nearby get an alert', 'Anyone within 10 km sees it in their list.'],
  ['🚶', 'A helper goes', 'One person taps “I’m going”, so others know.'],
  ['🏥', 'To a vet', 'The helper takes it to a clinic if it needs one.'],
  ['💚', 'Safe', 'The SOS is marked safe. Everyone can see how it ended.'],
];

export default function Help() {
  useTitle('First aid & help');
  const nav = useNavigate();
  return (
    <Screen>
      <AppBar title="First aid & help" />
      <Body>
        <section className="box mt-3">
          <h2 className="box-title">How JeevSetu works</h2>
          <ol className="how">
            {HOW.map(([emoji, title, text]) => (
              <li key={title}><span className="how-emoji">{emoji}</span><span><b>{title}</b><small>{text}</small></span></li>
            ))}
          </ol>
        </section>

        <p className="group-label">First aid (general tips, not a vet's advice)</p>
        <div className="group">
          {PROBLEMS.map((p) => (
            <Fold key={p.id} icon={p.emoji} title={p.label}>
              <ul className="tips">{[...FIRST_AID[p.id], VET_LINE].map((t) => <li key={t}>{t}</li>)}</ul>
            </Fold>
          ))}
        </div>

        <section className="box">
          <h2 className="box-title">Always</h2>
          <ul className="tips">{[...ALWAYS_TIPS, VET_LINE].map((t) => <li key={t}>{t}</li>)}</ul>
        </section>
        <section className="box">
          <h2 className="box-title">Make it safe first</h2>
          <ul className="tips">{SAFE_FIRST.map((t) => <li key={t}>{t}</li>)}</ul>
        </section>
        <section className="box">
          <h2 className="box-title">Wild animals (snake, monkey, peacock…)</h2>
          <p className="quote small-quote">{WILD_TEXT}</p>
        </section>

        <div className="group">
          <Row icon="phone" title="Helplines" sub="Emergency and animal helpline numbers" to="/helplines" />
          <Row icon="clinic" title="Vet clinics near me" to="/clinics" />
        </div>
        <div className="group">
          <Row icon="share" title="Share JeevSetu with friends" sub="More helpers nearby means faster help" href={appShareLink()} onClick={shareApp} />
          {/* only when the site was built with an admin number (VITE_ADMIN_WHATSAPP) */}
          {adminChat('help') && <Row icon="whatsapp" title="Message the admin on WhatsApp" sub="A problem with the app or your account" href={adminChat('help')} />}
        </div>
      </Body>
      <Foot><Button block onClick={() => nav('/help/check')}>What should I do?</Button></Foot>
    </Screen>
  );
}
