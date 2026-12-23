package com.jeevsetu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

// Table: photos. The picture itself is saved inside MySQL as bytes (LONGBLOB).
@Entity
@Table(name = "photos")
public class Photo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 30)
    private String contentType;         // image/jpeg, image/png or image/webp

    @Lob
    @Column(columnDefinition = "LONGBLOB")
    private byte[] data;                // the file bytes (max 5 MB)

    private boolean demo;               // a sample photo (DemoData): never deleted by the demo photo limit

    private LocalDateTime createdAt = LocalDateTime.now().withNano(0);

    public Photo() {
    }

    public Photo(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
