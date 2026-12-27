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

    // A small copy (short side 160 px, JPEG, about 6 KB) made when the photo is uploaded.
    // Lists show this one, so a row of 64 px pictures does not download the full photos.
    @Lob
    @Column(columnDefinition = "MEDIUMBLOB")
    private byte[] thumb;

    private boolean demo;               // a sample photo (DemoData): never deleted by the demo photo limit

    // These two are copied here so that showing a photo needs only this one row (no look-up of its SOS):
    private boolean hidden;             // true while the photo's SOS is removed by the admin
    private Long ownerId;               // the reporter of that SOS (they and the admin still see a hidden photo)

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

    public byte[] getThumb() { return thumb; }
    public void setThumb(byte[] thumb) { this.thumb = thumb; }

    public boolean isHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
