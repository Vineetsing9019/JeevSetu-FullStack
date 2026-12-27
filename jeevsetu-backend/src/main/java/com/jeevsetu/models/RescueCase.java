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
import jakarta.persistence.Version;

// Table: rescue_cases (one row = one SOS about an animal that needs help)
// Indexes: every list and count filters on removed + status and then on the place (latitude, longitude),
// so one index answers "active SOS near me"; a photo is checked by its photoId
@Entity
@Table(name = "rescue_cases", indexes = {
        @Index(name = "idx_cases_near", columnList = "removed,status,latitude,longitude"),
        @Index(name = "idx_cases_photo", columnList = "photoId") })
public class RescueCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Version number check: every save adds 1 to it. If two people press "I'm going" at the same
    // moment, the second save still has the old number, so it fails (409 "Someone else just changed this SOS").
    @Version
    private long version;

    // Every enum is saved as plain text (varchar), not as MySQL's own ENUM type.
    // With ENUM, adding a new value later (say Animal.RABBIT) would need a table change on an existing database.
    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "varchar(10)")
    private Animal animal;

    @Column(length = 40)
    private String animalOther;             // typed name when animal = OTHER (e.g. "Snake")

    @Enumerated(EnumType.STRING)
    @Column(length = 12, columnDefinition = "varchar(12)")
    private Problem problem;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "varchar(10)")
    private Urgency urgency;

    @Enumerated(EnumType.STRING)
    @Column(length = 8, columnDefinition = "varchar(8)")
    private CaseStatus status = CaseStatus.OPEN;

    @Column(length = 300)
    private String note;

    @Column(length = 200)
    private String address;

    @Column(length = 80)
    private String landmark;

    @Column(length = 40)
    private String city;

    private Double latitude;

    private Double longitude;

    // Only the photo id is kept here (no JPA link), so loading a list never loads the photo bytes
    private Long photoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id")
    private User reporter;                  // who sent the SOS

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "helper_id")
    private User helper;                    // who pressed "I'm going to help"

    private boolean reached;                // the helper reached the animal

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clinic_id")
    private Clinic clinic;                  // the clinic it was taken to (from our list)

    @Column(length = 100)
    private String clinicOther;             // or a clinic name the helper typed

    @Enumerated(EnumType.STRING)
    @Column(length = 16, columnDefinition = "varchar(16)")     // plain text, so a new reason (EXPIRED) needs no table change
    private CloseReason closeReason;

    @Column(length = 300)
    private String safeNote;

    private boolean removed;                // admin soft-hide (nothing is deleted)

    @Column(length = 200)
    private String removedReason;

    private int flagCount;                  // how many people said "this is fake"

    private boolean reviewed;               // admin pressed "Keep, it's real"

    private boolean demo;                   // sample data

    // true after "needs a helper again" was sent once for a hand-made release, so pressing
    // "I'm going" / "I can't go" again and again can't spam everyone nearby
    private boolean alertedAgain;

    private LocalDateTime createdAt = LocalDateTime.now().withNano(0);
    private LocalDateTime updatedAt = LocalDateTime.now().withNano(0);
    private LocalDateTime goingAt;
    private LocalDateTime reachedAt;
    // If the helper goes quiet, the SOS opens again by itself at this time (CaseTimeoutJob).
    // Set by "I'm going" (60 minutes), moved later by the helper's updates and by "I've reached".
    private LocalDateTime releaseAt;
    private LocalDateTime atVetAt;
    private LocalDateTime safeAt;
    private LocalDateTime closedAt;

    public RescueCase() {
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }

    public Animal getAnimal() { return animal; }
    public void setAnimal(Animal animal) { this.animal = animal; }

    public String getAnimalOther() { return animalOther; }
    public void setAnimalOther(String animalOther) { this.animalOther = animalOther; }

    public Problem getProblem() { return problem; }
    public void setProblem(Problem problem) { this.problem = problem; }

    public Urgency getUrgency() { return urgency; }
    public void setUrgency(Urgency urgency) { this.urgency = urgency; }

    public CaseStatus getStatus() { return status; }
    public void setStatus(CaseStatus status) { this.status = status; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getLandmark() { return landmark; }
    public void setLandmark(String landmark) { this.landmark = landmark; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Long getPhotoId() { return photoId; }
    public void setPhotoId(Long photoId) { this.photoId = photoId; }

    public User getReporter() { return reporter; }
    public void setReporter(User reporter) { this.reporter = reporter; }

    public User getHelper() { return helper; }
    public void setHelper(User helper) { this.helper = helper; }

    public boolean isReached() { return reached; }
    public void setReached(boolean reached) { this.reached = reached; }

    public Clinic getClinic() { return clinic; }
    public void setClinic(Clinic clinic) { this.clinic = clinic; }

    public String getClinicOther() { return clinicOther; }
    public void setClinicOther(String clinicOther) { this.clinicOther = clinicOther; }

    public CloseReason getCloseReason() { return closeReason; }
    public void setCloseReason(CloseReason closeReason) { this.closeReason = closeReason; }

    public String getSafeNote() { return safeNote; }
    public void setSafeNote(String safeNote) { this.safeNote = safeNote; }

    public boolean isRemoved() { return removed; }
    public void setRemoved(boolean removed) { this.removed = removed; }

    public String getRemovedReason() { return removedReason; }
    public void setRemovedReason(String removedReason) { this.removedReason = removedReason; }

    public int getFlagCount() { return flagCount; }
    public void setFlagCount(int flagCount) { this.flagCount = flagCount; }

    public boolean isReviewed() { return reviewed; }
    public void setReviewed(boolean reviewed) { this.reviewed = reviewed; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public boolean isAlertedAgain() { return alertedAgain; }
    public void setAlertedAgain(boolean alertedAgain) { this.alertedAgain = alertedAgain; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public LocalDateTime getGoingAt() { return goingAt; }
    public void setGoingAt(LocalDateTime goingAt) { this.goingAt = goingAt; }

    public LocalDateTime getReachedAt() { return reachedAt; }
    public void setReachedAt(LocalDateTime reachedAt) { this.reachedAt = reachedAt; }

    public LocalDateTime getReleaseAt() { return releaseAt; }
    public void setReleaseAt(LocalDateTime releaseAt) { this.releaseAt = releaseAt; }

    public LocalDateTime getAtVetAt() { return atVetAt; }
    public void setAtVetAt(LocalDateTime atVetAt) { this.atVetAt = atVetAt; }

    public LocalDateTime getSafeAt() { return safeAt; }
    public void setSafeAt(LocalDateTime safeAt) { this.safeAt = safeAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }

    // ---- small helpers ----

    // "Dog", or the typed name for OTHER ("Snake")
    public String getAnimalName() {
        if (animal == Animal.OTHER && animalOther != null && !animalOther.isBlank()) {
            return animalOther;
        }
        return animal == null ? "Animal" : animal.getLabel();
    }

    // "Dog · Bleeding"
    public String getTitle() {
        String problemLabel = problem == null ? "" : problem.getLabel();
        return getAnimalName() + " · " + problemLabel;
    }

    // "JS-1042"
    public String getCode() {
        return "JS-" + (1000 + (id == null ? 0 : id));
    }
}
