// Validation rules for every form (React Hook Form).
// The Spring Boot API checks the same rules again in dto/Forms.java (same patterns, same words),
// so wrong data is stopped in the browser AND on the server.

const trim = (v) => (typeof v === 'string' ? v.trim() : v);

// name: letters, spaces and dots, 2 to 40 (e.g. "Vineet Girase")
export const NAME = {
  required: 'Name must be 2-40 letters.',
  pattern: { value: /^[A-Za-z][A-Za-z .]{1,39}$/, message: 'Name must be 2-40 letters.' },
  setValueAs: trim,
};

// email: something@something.domain, max 60
export const EMAIL = {
  required: 'Enter a valid email.',
  pattern: { value: /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/, message: 'Enter a valid email.' },
  maxLength: { value: 60, message: 'Enter a valid email.' },
  setValueAs: (v) => (v || '').trim().toLowerCase(),
};

// Indian mobile number: 10 digits starting with 6, 7, 8 or 9
export const PHONE = {
  required: 'Enter a 10-digit mobile number.',
  pattern: { value: /^[6-9][0-9]{9}$/, message: 'Enter a 10-digit mobile number.' },
  setValueAs: trim,
};

// city: letters, spaces and dots, 2 to 40
export const CITY = {
  required: 'City must be 2-40 letters.',
  pattern: { value: /^[A-Za-z][A-Za-z .]{1,39}$/, message: 'City must be 2-40 letters.' },
  setValueAs: trim,
};

// password: 8 to 20 characters with upper case, lower case, a number and a symbol (e.g. Vineet@123)
const PASSWORD_TEXT = 'Password must be 8-20 characters with upper case, lower case, a number and a symbol.';
export const PASSWORD = {
  required: PASSWORD_TEXT,
  pattern: { value: /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,20}$/, message: PASSWORD_TEXT },
};

// login: the password is only required (no pattern, so we never hint what the rule is)
export const LOGIN_PASSWORD = { required: 'Enter your password.' };

export const OLD_PASSWORD = { required: 'Enter your old password.' };

// "confirm password" must match another field. Use: confirmOf(() => getValues('password'))
export const confirmOf = (getOther) => ({
  required: 'Passwords do not match.',
  validate: (v) => v === getOther() || 'Passwords do not match.',
});

// the 6-digit code sent by email
export const CODE = {
  required: 'Enter the 6-digit code.',
  pattern: { value: /^\d{6}$/, message: 'Enter the 6-digit code.' },
};

// optional text with only a maximum length
const maxOnly = (max, message) => ({
  maxLength: { value: max, message },
  setValueAs: trim,
});
export const PROFILE_ADDRESS = maxOnly(200, 'Address can be up to 200 characters.');
export const CASE_ADDRESS = maxOnly(200, 'Address can be up to 200 characters.');
export const NOTE = maxOnly(300, 'Note can be up to 300 characters.');
export const LANDMARK = maxOnly(80, 'Landmark can be up to 80 characters.');
export const FLAG_REASON = maxOnly(200, 'Reason can be up to 200 characters.');
export const LOCATION_NAME = maxOnly(80, 'Place name can be up to 80 characters.');

// text with a minimum and a maximum length (the spaces at the ends do not count)
const between = (min, max, message) => ({
  required: message,
  validate: (v) => {
    const t = (v || '').trim();
    return (t.length >= min && t.length <= max) || message;
  },
  setValueAs: trim,
});

// the animal's name when "Other" is picked (e.g. Snake): letters and spaces only
export const ANIMAL_OTHER = {
  required: 'Animal name must be 2-40 letters.',
  pattern: { value: /^[A-Za-z][A-Za-z ]{1,39}$/, message: 'Animal name must be 2-40 letters.' },
  setValueAs: trim,
};

export const UPDATE_TEXT = between(2, 500, 'Write 2-500 characters.');
export const CLINIC_OTHER = between(2, 100, 'Clinic name must be 2-100 characters.');
export const REMOVE_REASON = between(3, 200, 'Write a reason (3-200 characters).');

// admin: clinic and helpline forms
export const CLINIC_NAME = between(3, 80, 'Clinic name must be 3-80 characters.');
export const CLINIC_AREA = between(2, 40, 'Area must be 2-40 characters.');
export const CLINIC_ADDRESS = between(5, 200, 'Address must be 5-200 characters.');
export const HELPLINE_NAME = between(3, 60, 'Name must be 3-60 characters.');
export const ANY_PHONE = {
  required: 'Enter a valid phone number.',
  pattern: { value: /^[0-9+\- ]{3,16}$/, message: 'Enter a valid phone number.' },
  setValueAs: trim,
};
// a city for a helpline may also be "All India"
export const HELPLINE_CITY = CITY;

// a required choice (animal, problem, urgency, clinic type...)
export const CHOOSE = { required: 'Choose a valid option.' };

// latitude / longitude picked on the map
export const LATITUDE = {
  required: 'Pick the place on the map.',
  validate: (v) => (v !== '' && v !== null && Number(v) >= -90 && Number(v) <= 90) || 'Pick the place on the map.',
};
export const LONGITUDE = {
  required: 'Pick the place on the map.',
  validate: (v) => (v !== '' && v !== null && Number(v) >= -180 && Number(v) <= 180) || 'Pick the place on the map.',
};

// photo: JPG, PNG or WEBP, up to 5 MB (used by plain code, not a form field)
export function checkPhoto(file) {
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) return 'Photo must be a JPG, PNG or WEBP image.';
  if (file.size > 5 * 1024 * 1024) return 'Photo must be 5 MB or smaller.';
  return '';
}
