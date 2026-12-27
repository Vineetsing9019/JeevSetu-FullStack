package com.jeevsetu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// Table: notifications (the bell on Home: "Priya is going to help your SOS")
// The index answers "how many unseen notifications does this user have?" (asked every 30 seconds by each open app)
@Entity
@Table(name = "notifications", indexes = { @Index(name = "idx_notif_user_seen", columnList = "user_id,seen") })
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;                  // who gets it

    @Column(length = 200)
    private String message;

    @Column(length = 100)
    private String link;                // page to open, e.g. "/case/42"

    private boolean seen;

    private LocalDateTime createdAt = LocalDateTime.now().withNano(0);

    public Notification() {
    }

    public Notification(User user, String message, String link) {
        this.user = user;
        this.message = message;
        this.link = link;
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }

    public boolean isSeen() { return seen; }
    public void setSeen(boolean seen) { this.seen = seen; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
