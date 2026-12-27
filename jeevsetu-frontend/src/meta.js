// Fixed lists used everywhere: animals, problems, urgency, status, first-aid tips.
// The ids are the same as the Java enums on the server (Animal, Problem, Urgency, Status).

export const ANIMALS = [
  { id: 'DOG', label: 'Dog', emoji: '🐕', bg: ['#FDE7C8', '#F3BE85'] },
  { id: 'CAT', label: 'Cat', emoji: '🐈', bg: ['#ECE6FB', '#C9BCF2'] },
  { id: 'COW', label: 'Cow', emoji: '🐄', bg: ['#E3F1DF', '#B5DAAB'] },
  { id: 'GOAT', label: 'Goat', emoji: '🐐', bg: ['#F4ECDD', '#DCC7A2'] },
  { id: 'BIRD', label: 'Bird', emoji: '🐦', bg: ['#DDF0FA', '#A6D5EF'] },
  { id: 'MONKEY', label: 'Monkey', emoji: '🐒', bg: ['#F6E3D7', '#E0B497'] },
  { id: 'HORSE', label: 'Horse', emoji: '🐴', bg: ['#EDE2DA', '#CDB3A0'] },
  { id: 'OTHER', label: 'Other', emoji: '🐾', bg: ['#E9EDF2', '#C5CED9'] },
];

export const PROBLEMS = [
  { id: 'BLEEDING', label: 'Bleeding', emoji: '🩸', urgency: 'EMERGENCY' },
  { id: 'ACCIDENT', label: 'Hit by vehicle', emoji: '🚗', urgency: 'EMERGENCY' },
  { id: 'UNCONSCIOUS', label: 'Not moving', emoji: '😵', urgency: 'EMERGENCY' },
  { id: 'CANT_WALK', label: "Can't walk", emoji: '🦴', urgency: 'HELP' },
  { id: 'TRAPPED', label: 'Stuck / trapped', emoji: '🪤', urgency: 'HELP' },
  { id: 'SICK', label: 'Sick / vomiting', emoji: '🤒', urgency: 'HELP' },
  { id: 'SKIN', label: 'Ticks / skin', emoji: '🪲', urgency: 'HELP' },
  { id: 'WEAK', label: 'Weak / hungry', emoji: '🥣', urgency: 'HELP' },
];

// Two levels. The problem suggests one; the reporter can change it.
export const URGENCY = {
  EMERGENCY: { id: 'EMERGENCY', label: 'Emergency', emoji: '🚨', hint: 'Badly hurt or in danger. Needs help right now.' },
  HELP: { id: 'HELP', label: 'Needs help', emoji: '🩹', hint: 'Not in danger, but needs care today (e.g. skin, weak, limping).' },
};
export const URGENCY_LIST = ['EMERGENCY', 'HELP'];

export const STATUS = {
  OPEN: { label: 'Needs help' },
  GOING: { label: 'Someone is going' },
  AT_VET: { label: 'At the vet' },
  SAFE: { label: 'Safe' },
  CLOSED: { label: 'Closed' },
};
export const ACTIVE = ['OPEN', 'GOING', 'AT_VET'];
// Progress shown like an order tracker (Flipkart style).
export const TRACK = [
  { status: 'OPEN', label: 'SOS sent' },
  { status: 'GOING', label: 'Someone is going' },
  { status: 'AT_VET', label: 'At the vet' },
  { status: 'SAFE', label: 'Safe' },
];

export const CLOSE_REASONS = [
  { id: 'ALREADY_HELPED', label: 'Someone already helped it' },
  { id: 'ANIMAL_GONE', label: 'The animal is not there anymore' },
  { id: 'WRONG_REPORT', label: 'I reported it by mistake' },
  { id: 'OTHER', label: 'Another reason' },
];
// Reasons the server sets by itself (not in the list above, so nobody can pick them)
const AUTO_CLOSE_REASONS = { EXPIRED: 'Closed automatically after 7 days' };
// "ALREADY_HELPED" -> "Someone already helped it". A new value we do not know yet, like "NO_REPLY",
// is still shown in plain words: "No reply".
export function closeReasonLabel(id) {
  if (!id) return 'Closed';
  const known = CLOSE_REASONS.find((r) => r.id === id);
  if (known) return known.label;
  if (AUTO_CLOSE_REASONS[id]) return AUTO_CLOSE_REASONS[id];
  const words = String(id).replace(/_/g, ' ').toLowerCase();
  return words.charAt(0).toUpperCase() + words.slice(1);
}

export const CLINIC_TYPES = {
  GOVT: 'Govt vet hospital',
  PRIVATE: 'Private clinic',
  NGO: 'NGO / shelter',
  GAUSHALA: 'Gaushala (cattle)',
};
export const CLINIC_ICON = { GOVT: '🏛️', PRIVATE: '🩺', NGO: '🐾', GAUSHALA: '🐄' };

export const HELPLINE_KINDS = {
  EMERGENCY: 'Emergency',
  FIRE: 'Fire brigade',
  FOREST: 'Forest department',
  ANIMAL_HELPLINE: 'Animal helpline',
  NGO: 'Rescue group',
};
export const HELPLINE_ICON = { EMERGENCY: '🚨', FIRE: '🚒', FOREST: '🌳', ANIMAL_HELPLINE: '📞', NGO: '🤝' };

// The two numbers that are true everywhere in India. They are part of the app itself, so the Helplines
// page shows them at once: with no internet, and while the free server is still waking up.
export const ALWAYS_HELPLINES = [
  { id: 'always-112', name: 'Emergency (police, fire, ambulance)', kind: 'EMERGENCY', city: 'All India', phone: '112', demo: false },
  { id: 'always-101', name: 'Fire brigade', kind: 'FIRE', city: 'All India', phone: '101', demo: false },
];

// A demo clinic or helpline has a made-up number (like 98XXX-00001): never show a Call button for it.
export const isDemoPhone = (item) => item.demo || String(item.phone || '').includes('X');

export const VET_LINE = 'Contact a vet as soon as you can.';

// General first aid (not a vet's advice, no medicines). Every list ends with "Contact a vet".
export const FIRST_AID = {
  BLEEDING: ['Press a clean cloth on the wound. If blood soaks through, add more cloth on top.', 'Keep the animal still and calm.'],
  ACCIDENT: ['Move it off the road only if it is safe for you.', 'Slide it onto a board, sheet or blanket and keep the back straight.', 'No food or water until a vet sees it.'],
  UNCONSCIOUS: ['Check that it is breathing. Keep the head and neck straight.', 'Keep it in shade.', 'Do not pour water into the mouth.'],
  CANT_WALK: ['Do not force it to stand.', 'Lift it with a sheet or board under the whole body.'],
  TRAPPED: ['Do not pull hard. Cut thread or wire carefully.', 'Use a cloth or gloves; a scared animal may bite or scratch.', 'For drains, wells or heights, call the fire brigade or a rescue group.'],
  SICK: ['Keep it in a quiet, shady place with clean water nearby.', 'Note when it vomits and tell the vet.'],
  SKIN: ['Do not pull ticks off with bare fingers.', 'Keep it away from other animals until a vet sees it.'],
  WEAK: ['Offer clean water first, then a little plain food.', 'Keep it in shade.'],
};
export const ALWAYS_TIPS = [
  'Never give human medicines. Some are poison for animals.',
  'A hurt animal may bite out of pain or fear. Use a cloth or gloves.',
];
// "Make it safe first": shown on the SOS page and in the "I'm going" sheet
export const SAFE_FIRST = [
  'Do not stop in the middle of traffic. Park safely first.',
  'Move the animal off the road only if it is safe for you.',
  'Use a cloth or blanket, not bare hands.',
  'Keep a distance from big or wild animals (cows, bulls, horses, monkeys, snakes).',
  'At night, take a friend along.',
];
export const WILD_TEXT = 'Keep a distance. Call the forest department or a helpline. Do not try to catch or handle it.';

export const tipsFor = (problemId) => [...(FIRST_AID[problemId] || []), ...ALWAYS_TIPS, VET_LINE];

export const animal = (id) => ANIMALS.find((a) => a.id === id) || ANIMALS[ANIMALS.length - 1];
export const problem = (id) => PROBLEMS.find((p) => p.id === id) || PROBLEMS[PROBLEMS.length - 1];
// Name to show: the server sends animalName; a draft in the report form does not have it yet.
export const animalName = (c) => c.animalName || (c.animal === 'OTHER' && c.animalOther ? c.animalOther : animal(c.animal).label);
export const caseTitle = (c) => c.title || `${animalName(c)} · ${problem(c.problem).label}`;
// Place to show in a list: landmark, else address, else city
export const placeText = (c) => [c.landmark, c.address].filter(Boolean).join(', ') || c.city || 'Location on the map';

export const firstName = (name = '') => name.split(' ')[0];
export const initials = (name = '?') => name.split(' ').filter(Boolean).map((s) => s[0]).slice(0, 2).join('').toUpperCase();
