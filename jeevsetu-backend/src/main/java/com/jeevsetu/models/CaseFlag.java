package com.jeevsetu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Table: case_flags (one row = one person said "this SOS looks fake").
// The unique rule means one person can flag one SOS only once.
@Entity
@Table(name = "case_flags", uniqueConstraints = @UniqueConstraint(columnNames = { "case_id", "user_id" }))
public class CaseFlag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id")
    private RescueCase rescueCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(length = 200)
    private String reason;

    private LocalDateTime createdAt = LocalDateTime.now().withNano(0);

    public CaseFlag() {
    }

    public CaseFlag(RescueCase rescueCase, User user, String reason) {
        this.rescueCase = rescueCase;
        this.user = user;
        this.reason = reason;
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public RescueCase getRescueCase() { return rescueCase; }
    public void setRescueCase(RescueCase rescueCase) { this.rescueCase = rescueCase; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
