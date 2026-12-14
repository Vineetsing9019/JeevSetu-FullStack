import { useRef } from 'react';

// The 6 boxes for the email code. value is a text like "1234"; onChange gets the new text.
// Typing a digit jumps to the next box; Backspace on an empty box goes back; pasting "123456" fills all.
export default function CodeBoxes({ value = '', onChange, onBlur }) {
  const boxes = useRef([]);
  const digits = value.padEnd(6, ' ').slice(0, 6).split('');

  // put one digit at this place (or empty it when digit is ''). The other boxes do not move,
  // so deleting the 3rd digit leaves a gap ("12 456") that stays wrong until it is filled.
  function setDigit(index, digit) {
    const next = [...digits];
    next[index] = digit || ' ';
    onChange(next.join('').trimEnd());
  }

  function onType(index, e) {
    const typed = e.target.value.replace(/\D/g, '');
    if (typed.length > 1) {
      // pasted or auto-filled the whole code
      onChange(typed.slice(0, 6));
      boxes.current[Math.min(typed.length, 6) - 1]?.focus();
      return;
    }
    setDigit(index, typed);
    if (typed && index < 5) boxes.current[index + 1]?.focus();
  }

  function onKey(index, e) {
    if (e.key === 'Backspace' && digits[index] === ' ' && index > 0) boxes.current[index - 1]?.focus();
  }

  return (
    <div className="code-boxes">
      {digits.map((d, i) => (
        <input key={i} ref={(el) => { boxes.current[i] = el; }} className="code-box" inputMode="numeric"
          autoComplete={i === 0 ? 'one-time-code' : 'off'} aria-label={`Digit ${i + 1}`}
          maxLength={i === 0 ? 6 : 1} value={d.trim()} onBlur={onBlur}
          onFocus={(e) => e.target.select()}   // tap a box: its digit is selected, so typing replaces it
          onChange={(e) => onType(i, e)} onKeyDown={(e) => onKey(i, e)} />
      ))}
    </div>
  );
}
