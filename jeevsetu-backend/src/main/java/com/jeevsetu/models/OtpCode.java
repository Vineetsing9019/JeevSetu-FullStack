package com.jeevsetu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

// Table: otp_codes (the 6-digit codes sent by email)
// The index makes "the newest code for this email and purpose" fast
@Entity
@Table(name = "otp_codes", indexes = { @Index(name = "idx_otp_email_purpose", columnList = "email,purpose") })
public class OtpCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 60)
    private String email;

    @Column(length = 6)
    private String code;

    @Column(length = 16)
    private String purpose;             // VERIFY_EMAIL or RESET_PASSWORD

    private LocalDateTime expiresAt;    // 10 minutes after it was made

    private boolean used;

    private int attempts;               // wrong tries (max 5)

    private LocalDateTime createdAt = LocalDateTime.now();

    public OtpCode() {
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }

    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
