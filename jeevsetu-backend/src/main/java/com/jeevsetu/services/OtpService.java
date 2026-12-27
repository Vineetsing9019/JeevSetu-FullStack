package com.jeevsetu.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.models.OtpCode;
import com.jeevsetu.repositories.OtpCodeRepository;

// Makes a 6-digit code, emails it, and checks it later.
// Rules: valid 10 minutes, max 5 wrong tries, a new code only after 60 seconds.
@Service
public class OtpService {

    public static final String VERIFY_EMAIL = "VERIFY_EMAIL";
    public static final String RESET_PASSWORD = "RESET_PASSWORD";
    private static final int MAX_TRIES = 5;

    private final SecureRandom random = new SecureRandom();

    // SLF4J logger: every line gets the time, the level (INFO / WARN / ERROR), this class and the request id
    private static final Logger log = LoggerFactory.getLogger(OtpService.class);

    @Autowired
    private OtpCodeRepository otpCodeRepository;

    @Autowired
    private EmailService emailService;

    @Value("${app.otp.valid-minutes}")
    private int validMinutes;

    @Value("${app.otp.resend-seconds}")
    private int resendSeconds;

    // true only on your own PC (application.properties): when no email can be sent, the code is
    // printed in the STS console so you can still test. Always false on the online demo
    // (application-demo.properties), so codes never end up in the server logs there.
    @Value("${app.otp.print-code:false}")
    private boolean printCode;

    // true if a code was sent less than 60 seconds ago
    public boolean sentRecently(String email, String purpose) {
        Optional<OtpCode> last = otpCodeRepository.findFirstByEmailAndPurposeOrderByIdDesc(email, purpose);
        if (last.isEmpty()) {
            return false;
        }
        long seconds = Duration.between(last.get().getCreatedAt(), LocalDateTime.now()).getSeconds();
        return seconds < resendSeconds;
    }

    // the newest code if it can still be used (for demo mode, to show it again)
    public String latestValidCode(String email, String purpose) {
        Optional<OtpCode> last = otpCodeRepository.findFirstByEmailAndPurposeOrderByIdDesc(email, purpose);
        if (last.isEmpty() || last.get().isUsed() || last.get().getExpiresAt().isBefore(LocalDateTime.now())) {
            return null;
        }
        return last.get().getCode();
    }

    // Makes and saves a new code and emails it. Returns the code (shown on screen only in demo mode).
    // sendEmail = false for demo accounts (their emails are made up).
    public String sendCode(String email, String name, String purpose, boolean sendEmail) {

        // stop people from asking for codes again and again
        if (sentRecently(email, purpose)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait a minute before asking for a new code.");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));   // 000000 to 999999

        OtpCode otp = new OtpCode();
        otp.setEmail(email);
        otp.setCode(code);
        otp.setPurpose(purpose);
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(validMinutes));
        otpCodeRepository.save(otp);

        // on your own PC only: without Gmail set up (or for demo accounts) the code is printed here for testing
        if (printCode && (!sendEmail || !emailService.isConfigured())) {
            log.info("======== Code for {} ({}): {} ========", email, purpose, code);
        }

        if (sendEmail) {
            String why = VERIFY_EMAIL.equals(purpose) ? "verify your email" : "reset your password";
            String subject = VERIFY_EMAIL.equals(purpose) ? "Your JeevSetu verification code" : "Your JeevSetu password reset code";
            String body = "<p>Hi " + name + ",</p>"
                    + "<p>Use this code to " + why + ":</p>"
                    + "<p style='font-size:32px;font-weight:bold;letter-spacing:8px;color:#111827;margin:16px 0'>" + code + "</p>"
                    + "<p>The code is valid for " + validMinutes + " minutes. Do not share it with anyone.</p>"
                    + "<p>If you did not ask for this, you can ignore this email.</p>";
            try {
                emailService.send(email, subject, code + " is your code", body);
            } catch (RuntimeException e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
            }
        }
        return code;
    }

    // Throws 400 if the code is wrong, used or expired. Marks it used when it is right.
    public void checkCode(String email, String purpose, String code) {
        Optional<OtpCode> found = otpCodeRepository.findFirstByEmailAndPurposeOrderByIdDesc(email, purpose);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wrong or expired code.");
        }
        OtpCode otp = found.get();

        if (otp.getAttempts() >= MAX_TRIES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too many tries. Ask for a new code.");
        }
        if (otp.isUsed() || otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wrong or expired code.");
        }
        // Count this try in the database FIRST, then look at the code. So even 40 guesses sent at the same
        // moment get only 5 looks in total (the count is one UPDATE, see OtpCodeRepository.addTry).
        if (otpCodeRepository.addTry(otp.getId(), MAX_TRIES) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too many tries. Ask for a new code.");
        }
        if (!otp.getCode().equals(code)) {
            if (otp.getAttempts() + 1 >= MAX_TRIES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too many tries. Ask for a new code.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wrong or expired code.");
        }
        // one code = one use, even if it is sent twice at the same moment
        if (otpCodeRepository.markUsed(otp.getId()) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wrong or expired code.");
        }
    }
}
