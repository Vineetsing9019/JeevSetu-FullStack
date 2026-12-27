package com.jeevsetu.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// All the forms React sends, in one file, with the same rules as the React file src/rules.js.
// A "record" is a small class: fields + constructor + getters are written for us.
// The short block "{ ... }" inside a record (compact constructor) trims the text before it is checked.
public class Forms {

    // ---------- the rules (regular expressions) ----------
    // \p{L} = a letter of ANY language (English, Marathi, Hindi ...), \p{M} = the marks that join to a letter
    // (the matras in "विनीत"). So names and cities can be typed in Devanagari too. Also allowed: space . ' ’ -
    public static final String NAME = "^[\\p{L}\\p{M}][\\p{L}\\p{M} .'’-]{1,39}$";
    public static final String CITY = "^[\\p{L}\\p{M}][\\p{L}\\p{M} .'’-]{1,39}$";
    public static final String EMAIL = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
    public static final String PHONE = "^[6-9][0-9]{9}$";
    public static final String PASSWORD = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,20}$";
    public static final String CODE = "^\\d{6}$";
    public static final String ANIMAL_OTHER = "^[\\p{L}\\p{M}][\\p{L}\\p{M} -]{1,39}$";
    // digits, +, - and spaces, 3-16 long, with at least 3 digits in it (so "- - -" is not a phone number)
    public static final String CLINIC_PHONE = "^(?=(?:.*\\d){3})[0-9+\\- ]{3,16}$";

    // enum values (an exact word from the list)
    public static final String ANIMALS = "^(DOG|CAT|COW|GOAT|BIRD|MONKEY|HORSE|OTHER)$";
    public static final String PROBLEMS = "^(BLEEDING|ACCIDENT|UNCONSCIOUS|CANT_WALK|TRAPPED|SICK|SKIN|WEAK)$";
    public static final String URGENCIES = "^(EMERGENCY|HELP)$";
    public static final String CLOSE_REASONS = "^(ALREADY_HELPED|ANIMAL_GONE|WRONG_REPORT|OTHER)$";
    public static final String CLINIC_TYPES = "^(GOVT|PRIVATE|NGO|GAUSHALA)$";
    public static final String HELPLINE_KINDS = "^(EMERGENCY|FIRE|FOREST|ANIMAL_HELPLINE|NGO)$";
    public static final String PURPOSES = "^(VERIFY_EMAIL|RESET_PASSWORD)$";

    // ---------- the messages ----------
    public static final String MSG_NAME = "Name must be 2-40 letters.";
    public static final String MSG_EMAIL = "Enter a valid email.";
    public static final String MSG_PHONE = "Enter a 10-digit mobile number.";
    public static final String MSG_CITY = "City must be 2-40 letters.";
    public static final String MSG_PASSWORD = "Password must be 8-20 characters with upper case, lower case, a number and a symbol.";
    public static final String MSG_CODE = "Enter the 6-digit code.";
    public static final String MSG_OPTION = "Choose a valid option.";
    public static final String MSG_PLACE = "Pick the place on the map.";
    public static final String MSG_ADDRESS = "Address can be up to 200 characters.";
    public static final String MSG_NOTE = "Note can be up to 300 characters.";
    public static final String MSG_ANIMAL_OTHER = "Animal name must be 2-40 letters.";
    public static final String MSG_PHONE_ANY = "Enter a valid phone number.";

    // Trim the text; an empty text becomes null (so optional fields stay empty)
    public static String clean(String text) {
        if (text == null) return null;
        String t = text.trim();
        return t.isEmpty() ? null : t;
    }

    // Trim and make the email lower case
    public static String cleanEmail(String email) {
        String t = clean(email);
        return t == null ? null : t.toLowerCase();
    }

    // ---------- auth ----------

    public record RegisterForm(
            @NotBlank(message = MSG_NAME) @Pattern(regexp = NAME, message = MSG_NAME) String name,
            @NotBlank(message = MSG_EMAIL) @Size(max = 60, message = MSG_EMAIL) @Pattern(regexp = EMAIL, message = MSG_EMAIL) String email,
            @NotBlank(message = MSG_PHONE) @Pattern(regexp = PHONE, message = MSG_PHONE) String phone,
            @NotBlank(message = MSG_CITY) @Pattern(regexp = CITY, message = MSG_CITY) String city,
            @NotBlank(message = MSG_PASSWORD) @Pattern(regexp = PASSWORD, message = MSG_PASSWORD) String password) {
        public RegisterForm {
            name = clean(name);
            email = cleanEmail(email);
            phone = clean(phone);
            city = clean(city);
        }
    }

    public record VerifyForm(
            @NotBlank(message = MSG_EMAIL) @Pattern(regexp = EMAIL, message = MSG_EMAIL) String email,
            @NotBlank(message = MSG_CODE) @Pattern(regexp = CODE, message = MSG_CODE) String code) {
        public VerifyForm {
            email = cleanEmail(email);
            code = clean(code);
        }
    }

    public record ResendForm(
            @NotBlank(message = MSG_EMAIL) @Pattern(regexp = EMAIL, message = MSG_EMAIL) String email,
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = PURPOSES, message = MSG_OPTION) String purpose) {
        public ResendForm {
            email = cleanEmail(email);
            purpose = clean(purpose);
        }
    }

    // Login: only "not empty" for the password (no rule, so old passwords still work)
    public record LoginForm(
            @NotBlank(message = MSG_EMAIL) @Pattern(regexp = EMAIL, message = MSG_EMAIL) String email,
            @NotBlank(message = "Enter your password.") String password) {
        public LoginForm {
            email = cleanEmail(email);
        }
    }

    public record EmailForm(
            @NotBlank(message = MSG_EMAIL) @Size(max = 60, message = MSG_EMAIL) @Pattern(regexp = EMAIL, message = MSG_EMAIL) String email) {
        public EmailForm {
            email = cleanEmail(email);
        }
    }

    public record ResetForm(
            @NotBlank(message = MSG_EMAIL) @Pattern(regexp = EMAIL, message = MSG_EMAIL) String email,
            @NotBlank(message = MSG_CODE) @Pattern(regexp = CODE, message = MSG_CODE) String code,
            @NotBlank(message = MSG_PASSWORD) @Pattern(regexp = PASSWORD, message = MSG_PASSWORD) String newPassword) {
        public ResetForm {
            email = cleanEmail(email);
            code = clean(code);
        }
    }

    // ---------- my profile ----------

    public record ProfileForm(
            @NotBlank(message = MSG_NAME) @Pattern(regexp = NAME, message = MSG_NAME) String name,
            @NotBlank(message = MSG_PHONE) @Pattern(regexp = PHONE, message = MSG_PHONE) String phone,
            @NotBlank(message = MSG_CITY) @Pattern(regexp = CITY, message = MSG_CITY) String city,
            @Size(max = 200, message = MSG_ADDRESS) String address) {
        public ProfileForm {
            name = clean(name);
            phone = clean(phone);
            city = clean(city);
            address = clean(address);
        }
    }

    public record PasswordForm(
            @NotBlank(message = "Enter your old password.") String oldPassword,
            @NotBlank(message = MSG_PASSWORD) @Pattern(regexp = PASSWORD, message = MSG_PASSWORD) String newPassword) {
    }

    public record LocationForm(
            @NotNull(message = MSG_PLACE) @DecimalMin(value = "-90", message = MSG_PLACE) @DecimalMax(value = "90", message = MSG_PLACE) Double latitude,
            @NotNull(message = MSG_PLACE) @DecimalMin(value = "-180", message = MSG_PLACE) @DecimalMax(value = "180", message = MSG_PLACE) Double longitude,
            @Size(max = 80, message = "Place name can be up to 80 characters.") String locationName) {
        public LocationForm {
            locationName = clean(locationName);
        }
    }

    // ---------- SOS (these come as multipart form fields, not JSON) ----------

    // "animalOther" is required only when animal = OTHER; CaseService checks that with ANIMAL_OTHER.
    public record CaseForm(
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = ANIMALS, message = MSG_OPTION) String animal,
            String animalOther,
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = PROBLEMS, message = MSG_OPTION) String problem,
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = URGENCIES, message = MSG_OPTION) String urgency,
            @Size(max = 300, message = MSG_NOTE) String note,
            @Size(max = 200, message = MSG_ADDRESS) String address,
            @Size(max = 80, message = "Landmark can be up to 80 characters.") String landmark,
            @Size(max = 40, message = MSG_CITY) String city,
            @NotNull(message = MSG_PLACE) @DecimalMin(value = "-90", message = MSG_PLACE) @DecimalMax(value = "90", message = MSG_PLACE) Double latitude,
            @NotNull(message = MSG_PLACE) @DecimalMin(value = "-180", message = MSG_PLACE) @DecimalMax(value = "180", message = MSG_PLACE) Double longitude) {
        public CaseForm {
            animal = clean(animal);
            animalOther = clean(animalOther);
            problem = clean(problem);
            urgency = clean(urgency);
            note = clean(note);
            address = clean(address);
            landmark = clean(landmark);
            city = clean(city);
        }
    }

    public record UpdateForm(
            @NotBlank(message = "Write 2-500 characters.") @Size(min = 2, max = 500, message = "Write 2-500 characters.") String text) {
        public UpdateForm {
            text = clean(text);
        }
    }

    // exactly one of the two must be filled: CaseService checks that
    public record AtVetForm(
            Long clinicId,
            @Size(min = 2, max = 100, message = "Clinic name must be 2-100 characters.") String clinicOther) {
        public AtVetForm {
            clinicOther = clean(clinicOther);
        }
    }

    public record SafeForm(
            @Size(max = 300, message = MSG_NOTE) String note) {
        public SafeForm {
            note = clean(note);
        }
    }

    public record CloseForm(
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = CLOSE_REASONS, message = MSG_OPTION) String reason) {
        public CloseForm {
            reason = clean(reason);
        }
    }

    public record FlagForm(
            @Size(max = 200, message = "Reason can be up to 200 characters.") String reason) {
        public FlagForm {
            reason = clean(reason);
        }
    }

    // ---------- admin ----------

    public record RemoveForm(
            @NotBlank(message = "Write a reason (3-200 characters).") @Size(min = 3, max = 200, message = "Write a reason (3-200 characters).") String reason) {
        public RemoveForm {
            reason = clean(reason);
        }
    }

    public record ClinicForm(
            @NotBlank(message = "Clinic name must be 3-80 characters.") @Size(min = 3, max = 80, message = "Clinic name must be 3-80 characters.") String name,
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = CLINIC_TYPES, message = MSG_OPTION) String type,
            @NotBlank(message = "Area must be 2-40 characters.") @Size(min = 2, max = 40, message = "Area must be 2-40 characters.") String area,
            @NotBlank(message = "Address must be 5-200 characters.") @Size(min = 5, max = 200, message = "Address must be 5-200 characters.") String address,
            @NotBlank(message = MSG_CITY) @Pattern(regexp = CITY, message = MSG_CITY) String city,
            @NotBlank(message = MSG_PHONE_ANY) @Pattern(regexp = CLINIC_PHONE, message = MSG_PHONE_ANY) String phone,
            @NotNull(message = MSG_PLACE) @DecimalMin(value = "-90", message = MSG_PLACE) @DecimalMax(value = "90", message = MSG_PLACE) Double latitude,
            @NotNull(message = MSG_PLACE) @DecimalMin(value = "-180", message = MSG_PLACE) @DecimalMax(value = "180", message = MSG_PLACE) Double longitude,
            Boolean open24h) {
        public ClinicForm {
            name = clean(name);
            type = clean(type);
            area = clean(area);
            address = clean(address);
            city = clean(city);
            phone = clean(phone);
        }
    }

    public record HelplineForm(
            @NotBlank(message = "Name must be 3-60 characters.") @Size(min = 3, max = 60, message = "Name must be 3-60 characters.") String name,
            @NotBlank(message = MSG_OPTION) @Pattern(regexp = HELPLINE_KINDS, message = MSG_OPTION) String kind,
            @NotBlank(message = MSG_CITY) @Pattern(regexp = CITY, message = MSG_CITY) String city,
            @NotBlank(message = MSG_PHONE_ANY) @Pattern(regexp = CLINIC_PHONE, message = MSG_PHONE_ANY) String phone) {
        public HelplineForm {
            name = clean(name);
            kind = clean(kind);
            city = clean(city);
            phone = clean(phone);
        }
    }
}
