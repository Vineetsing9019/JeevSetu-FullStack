package com.jeevsetu.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.jeevsetu.models.User;

import jakarta.mail.internet.MimeMessage;

// Sends real emails through Gmail (settings in application.properties / secret.properties)
@Service
public class EmailService {

    // SLF4J logger: every line gets the time, the level (INFO / WARN / ERROR), this class and the request id
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    // false = never send (the tests turn this off: their made-up addresses would only bounce back)
    @Value("${app.mail.enabled:true}")
    private boolean mailEnabled;

    // false = the Gmail account is not set up (then the code is printed in the console)
    public boolean isConfigured() {
        return mailEnabled && fromEmail != null && !fromEmail.isBlank();
    }

    // Send now. If it fails, an error goes back (used for codes, the user must know).
    public void send(String to, String subject, String heading, String bodyHtml) {
        if (!isConfigured()) {
            log.info("Email not set up, not sent: {}", subject);       // no email address in the logs
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromEmail, "JeevSetu");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(template(heading, bodyHtml), true);   // true = HTML email
            mailSender.send(message);
            log.info("Email sent: {}", subject);
        } catch (Exception e) {
            log.warn("Email failed: {} | {}", subject, e.getMessage());
            throw new RuntimeException("Could not send the email. Please try again in a minute.");
        }
    }

    // Send, but never break the action if the email fails (welcome email ...).
    // Demo accounts have made-up emails, so nothing is sent to them.
    public void sendToUser(User user, String subject, String heading, String bodyHtml) {
        if (user == null || user.isDemoAccount()) {
            return;
        }
        try {
            send(user.getEmail(), subject, heading, bodyHtml);
        } catch (RuntimeException e) {
            // already written to the log
        }
    }

    // Simple email design: dark header, white box, footer
    private String template(String heading, String bodyHtml) {
        return "<div style='font-family:Arial,sans-serif;background:#f4f5f7;padding:24px'>"
                + "<div style='max-width:520px;margin:auto;background:#fff;border-radius:12px;overflow:hidden;border:1px solid #e5e7eb'>"
                + "<div style='background:#111827;color:#fff;padding:16px 22px;font-size:20px;font-weight:bold'>JeevSetu</div>"
                + "<div style='padding:22px;color:#1f2937;font-size:15px;line-height:1.6'>"
                + "<h2 style='margin:0 0 12px;font-size:19px'>" + heading + "</h2>" + bodyHtml + "</div>"
                + "<div style='padding:14px 22px;background:#f8f9fa;color:#6b7280;font-size:12px'>"
                + "JeevSetu - help for hurt animals near you. You got this email because of an action on your account.</div>"
                + "</div></div>";
    }
}
