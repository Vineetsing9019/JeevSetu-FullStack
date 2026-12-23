package com.jeevsetu.services;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.config.JwtTokenUtil;
import com.jeevsetu.config.NotVerifiedException;
import com.jeevsetu.dto.Dtos.AuthResponse;
import com.jeevsetu.dto.Dtos.UserDto;
import com.jeevsetu.dto.Forms.EmailForm;
import com.jeevsetu.dto.Forms.LocationForm;
import com.jeevsetu.dto.Forms.LoginForm;
import com.jeevsetu.dto.Forms.PasswordForm;
import com.jeevsetu.dto.Forms.ProfileForm;
import com.jeevsetu.dto.Forms.RegisterForm;
import com.jeevsetu.dto.Forms.ResendForm;
import com.jeevsetu.dto.Forms.ResetForm;
import com.jeevsetu.dto.Forms.VerifyForm;
import com.jeevsetu.models.Role;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.UserRepository;

// Register, email code, login, forgot / reset password, and "my profile"
@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @Autowired
    private OtpService otpService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CaseMapper mapper;

    // true only on the free online demo (Render blocks email), then the code is shown on screen
    @Value("${app.demo.show-code:false}")
    private boolean showCode;

    // { "message": text } and, in demo mode, "devCode"
    private Map<String, Object> message(String text, String code) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", text);
        if (showCode && code != null) {
            body.put("devCode", code);
        }
        return body;
    }

    private static final int MAX_WRONG_PASSWORDS = 5;
    private static final int LOCK_MINUTES = 10;

    private AuthResponse loginResponse(User user) {
        return new AuthResponse(jwtTokenUtil.generateToken(user), mapper.user(user));
    }

    // On the online demo everybody knows the sample passwords (they are on the login screen).
    // So nobody may reset or change the password of a sample account there, or a stranger
    // could lock the admin out during the viva. Accounts made on the demo work normally.
    private void stopIfDemoSample(User user, String text) {
        if (showCode && user.isDemoAccount()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, text);
        }
    }

    // On the public demo no email can be sent, and showing a reset code on screen would let anyone
    // take over any account made there. So password reset is simply off on the demo.
    public static final String DEMO_NO_RESET =
            "The free demo can't send emails, so password reset is off here. Make a new account or use Try as User.";

    private void stopResetOnDemo() {
        if (showCode) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, DEMO_NO_RESET);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

    // ---------- register + verify ----------

    public Map<String, Object> register(RegisterForm form) {
        Optional<User> existing = userRepository.findByEmailIgnoreCase(form.email());
        if (existing.isPresent() && existing.get().isVerified()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists. Please log in.");
        }

        // All checks come BEFORE saving, so a refused sign-up never changes anything.
        // 1) a code was sent less than a minute ago -> 429
        if (otpService.sentRecently(form.email(), OtpService.VERIFY_EMAIL)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait a minute before asking for a new code.");
        }
        // 2) someone already signed up with this email and their code is still valid -> do not overwrite
        //    (else a stranger could put their own password on it before the real owner types the code)
        if (existing.isPresent() && otpService.latestValidCode(form.email(), OtpService.VERIFY_EMAIL) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A code was already sent to this email. Enter it or wait 10 minutes.");
        }

        // a new user, or an old one that never entered the code and whose code has expired (we overwrite it)
        User user = existing.isPresent() ? existing.get() : new User();
        user.setName(form.name());
        user.setEmail(form.email());
        user.setPhone(form.phone());
        user.setCity(form.city());
        user.setPassword(passwordEncoder.encode(form.password()));
        user.setRole(Role.USER);
        user.setVerified(false);
        user.setActive(true);
        user.setDemoAccount(false);
        userRepository.save(user);

        String code = otpService.sendCode(user.getEmail(), user.getName(), OtpService.VERIFY_EMAIL, true);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "We sent a 6-digit code to " + user.getEmail() + ".");
        body.put("email", user.getEmail());
        if (showCode) {
            body.put("devCode", code);
        }
        return body;
    }

    public AuthResponse verifyEmail(VerifyForm form) {
        User user = userRepository.findByEmailIgnoreCase(form.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wrong or expired code."));

        otpService.checkCode(user.getEmail(), OtpService.VERIFY_EMAIL, form.code());

        boolean firstTime = !user.isVerified();
        user.setVerified(true);
        userRepository.save(user);

        if (firstTime) {
            notificationService.notify(user, "Welcome to JeevSetu! Set your location to get SOS alerts near you.", "/profile");
            emailService.sendToUser(user, "Welcome to JeevSetu", "Welcome, " + user.getFirstName() + "!",
                    "<p>Your email is verified and your account is ready.</p>"
                    + "<p>When you see a hurt animal, open JeevSetu, take a photo and send an SOS. People near you will see it.</p>");
        }
        return loginResponse(user);
    }

    public Map<String, Object> resendCode(ResendForm form) {
        boolean wantsVerify = OtpService.VERIFY_EMAIL.equals(form.purpose());
        if (!wantsVerify) {
            stopResetOnDemo();      // a reset code is never shown on screen
        }
        Optional<User> found = userRepository.findByEmailIgnoreCase(form.email());
        String code = null;
        if (found.isPresent()) {
            User user = found.get();
            // a verify code only makes sense for an account that is not verified yet
            if (!wantsVerify || !user.isVerified()) {
                code = otpService.sendCode(user.getEmail(), user.getName(), form.purpose(), !user.isDemoAccount());
            }
        }
        // the same answer for unknown emails, so nobody can find out who has an account.
        // Only a verify code may go back on the demo (devCode): it proves an email the person typed themself.
        return message("We sent a new code.", wantsVerify ? code : null);
    }

    // ---------- login ----------

    public AuthResponse login(LoginForm form) {
        Optional<User> found = userRepository.findByEmailIgnoreCase(form.email());

        // the same message for "no such email" and "wrong password"
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
        }
        User user = found.get();

        // after 5 wrong passwords in a row the account waits 10 minutes (stops password guessing)
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many tries. Try again in 10 minutes.");
        }

        if (!passwordEncoder.matches(form.password(), user.getPassword())) {
            // On the public demo the sample accounts (Try as User / Try as Admin) are never locked,
            // or a stranger could lock the admin out with 5 wrong passwords. The rate limit
            // (RateLimitFilter: 10 logins a minute per IP) stops password guessing there instead.
            if (showCode && user.isDemoAccount()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
            }
            user.setFailedLogins(user.getFailedLogins() + 1);
            if (user.getFailedLogins() >= MAX_WRONG_PASSWORDS) {
                user.setFailedLogins(0);
                user.setLockedUntil(now().plusMinutes(LOCK_MINUTES));
                userRepository.save(user);
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many tries. Try again in 10 minutes.");
            }
            userRepository.save(user);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
        }

        // the right password: start counting again from 0
        if (user.getFailedLogins() > 0 || user.getLockedUntil() != null) {
            user.setFailedLogins(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }

        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is blocked. Please contact the admin.");
        }

        if (!user.isVerified()) {
            String code;
            if (otpService.sentRecently(user.getEmail(), OtpService.VERIFY_EMAIL)) {
                code = otpService.latestValidCode(user.getEmail(), OtpService.VERIFY_EMAIL);   // don't send again so soon
            } else {
                code = otpService.sendCode(user.getEmail(), user.getName(), OtpService.VERIFY_EMAIL, !user.isDemoAccount());
            }
            throw new NotVerifiedException(user.getEmail(), "Please verify your email first. We sent you a new code.",
                    showCode ? code : null);
        }

        return loginResponse(user);
    }

    // ---------- forgot / reset password ----------

    public Map<String, Object> forgotPassword(EmailForm form) {
        stopResetOnDemo();      // the same answer for every email, so it tells nobody who has an account
        Optional<User> found = userRepository.findByEmailIgnoreCase(form.email());
        if (found.isPresent()) {
            User user = found.get();
            otpService.sendCode(user.getEmail(), user.getName(), OtpService.RESET_PASSWORD, !user.isDemoAccount());
        }
        // the reset code is never sent back (no devCode): it must only arrive by email
        return message("If this email has an account, we sent a code to it.", null);
    }

    public Map<String, Object> resetPassword(ResetForm form) {
        stopResetOnDemo();
        User user = userRepository.findByEmailIgnoreCase(form.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wrong or expired code."));

        otpService.checkCode(user.getEmail(), OtpService.RESET_PASSWORD, form.code());

        user.setPassword(passwordEncoder.encode(form.newPassword()));
        user.setVerified(true);         // the code came to this email, so the email is real
        user.setPasswordChangedAt(now());   // old login tokens (for example on a lost phone) stop working
        user.setFailedLogins(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        return message("Password changed. Please log in.", null);
    }

    // ---------- my profile ----------

    public UserDto updateProfile(User me, ProfileForm form) {
        me.setName(form.name());
        me.setPhone(form.phone());
        me.setCity(form.city());
        me.setAddress(form.address());
        return mapper.user(userRepository.save(me));
    }

    public Map<String, Object> changePassword(User me, PasswordForm form) {
        stopIfDemoSample(me, "Changing the password is turned off for sample accounts on the demo.");
        if (!passwordEncoder.matches(form.oldPassword(), me.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Old password is wrong.");
        }
        if (form.oldPassword().equals(form.newPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different from the old one.");
        }
        me.setPassword(passwordEncoder.encode(form.newPassword()));
        me.setPasswordChangedAt(now());     // every old login token stops working ...
        userRepository.save(me);

        // ... so this phone gets a new token and stays logged in
        Map<String, Object> body = message("Password changed.", null);
        body.put("token", jwtTokenUtil.generateToken(me));
        body.put("user", mapper.user(me));
        return body;
    }

    public UserDto updateLocation(User me, LocationForm form) {
        me.setLatitude(form.latitude());
        me.setLongitude(form.longitude());
        me.setLocationName(form.locationName());
        return mapper.user(userRepository.save(me));
    }
}
