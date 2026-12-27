// First screen for a new user: 3 short slides about what the app does, one button.
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Body, Button, Foot, Screen, useTitle } from '../ui';
import GuestLinks from '../components/GuestLinks';

const SLIDES = [
  { art: ['🐕', '🐄', '🐦', '🐈', '🐐'], title: 'Help a hurt animal in 1 minute', text: "Saw an animal in pain but you can't stay? Take a photo and send an SOS." },
  { art: ['📍', '🚶', '🛵', '🙋', '🗺️'], title: 'People nearby come to help', text: 'Your location is added for you. People near the spot see it and tap “I’m going”.' },
  { art: ['💚', '🏥', '🐾', '🩹', '✅'], title: 'Follow it until it is safe', text: 'See every update, like tracking an order: someone is going, at the vet, safe.' },
];

export default function Welcome() {
  useTitle('Welcome');
  const nav = useNavigate();
  const [i, setI] = useState(0);
  const slide = SLIDES[i];
  const last = i === SLIDES.length - 1;

  // remember that this person has seen the slides, so next time they go straight to Login
  const go = (to) => {
    localStorage.setItem('js-seen-welcome', '1');
    nav(to);
  };

  return (
    <Screen className="welcome">
      <Body>
        {/* the slides are optional reading: "Skip" goes straight to the sign-up form */}
        {!last && <button type="button" className="link-btn welcome-skip" onClick={() => go('/register')}>Skip</button>}
        <div className="welcome-art" aria-hidden="true">
          <span className="w-main">{slide.art[0]}</span>
          <span className="w-a">{slide.art[1]}</span>
          <span className="w-b">{slide.art[2]}</span>
          <span className="w-c">{slide.art[3]}</span>
          <span className="w-d">{slide.art[4]}</span>
        </div>
        <div className="welcome-text">
          <p className="brand-name">🐾 JeevSetu</p>
          <h1>{slide.title}</h1>
          <p>{slide.text}</p>
        </div>
        <div className="dots" aria-label={`Slide ${i + 1} of ${SLIDES.length}`}>
          {SLIDES.map((s, n) => (
            <button key={s.title} type="button" className={n === i ? 'on' : ''} aria-label={`Slide ${n + 1}`} onClick={() => setI(n)} />
          ))}
        </div>
      </Body>
      <Foot>
        <div className="stack">
          {last
            ? <Button block onClick={() => go('/register')}>Get started</Button>
            : <Button block onClick={() => setI(i + 1)}>Next</Button>}
          <Button variant="text" block onClick={() => go('/login')}>I already have an account</Button>
          <GuestLinks />
        </div>
      </Foot>
    </Screen>
  );
}
