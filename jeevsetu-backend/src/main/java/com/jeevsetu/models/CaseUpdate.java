package com.jeevsetu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// Table: case_updates (one line in the timeline of an SOS)
// The index makes "which timeline lines use these photos?" fast (the demo's photo limit clears them)
@Entity
@Table(name = "case_updates", indexes = { @Index(name = "idx_updates_photo", columnList = "photoId") })
public class CaseUpdate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id")
    private RescueCase rescueCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;                  // who wrote it (or whose action made the STATUS line)

    @Column(length = 500)
    private String text;

    private Long photoId;               // optional photo (plain id, no JPA link)

    @Enumerated(EnumType.STRING)
    @Column(length = 6, columnDefinition = "varchar(6)")
    private UpdateType type = UpdateType.UPDATE;

    private boolean demo;               // sample data (DemoData): can't be deleted on the public demo

    private LocalDateTime createdAt = LocalDateTime.now().withNano(0);

    public CaseUpdate() {
    }

    public CaseUpdate(RescueCase rescueCase, User user, String text, UpdateType type) {
        this.rescueCase = rescueCase;
        this.user = user;
        this.text = text;
        this.type = type;
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public RescueCase getRescueCase() { return rescueCase; }
    public void setRescueCase(RescueCase rescueCase) { this.rescueCase = rescueCase; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public Long getPhotoId() { return photoId; }
    public void setPhotoId(Long photoId) { this.photoId = photoId; }

    public UpdateType getType() { return type; }
    public void setType(UpdateType type) { this.type = type; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
