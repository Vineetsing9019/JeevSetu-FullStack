package com.jeevsetu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

// Table: users (one row = one person who can log in)
// The index on latitude, longitude makes "people near this SOS" fast (see CaseService.create)
@Entity
@Table(name = "users", indexes = { @Index(name = "idx_users_place", columnList = "latitude,longitude") })
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 40)
    private String name;

    @Column(length = 60, unique = true, nullable = false)
    private String email;

    @Column(length = 100)
    private String password;            // BCrypt hash, never the real password

    @Column(length = 10)
    private String phone;               // private: never shown on public screens

    @Column(length = 40)
    private String city;

    @Column(length = 200)
    private String address;             // optional, private

    @Enumerated(EnumType.STRING)        // saved as the word "USER" / "ADMIN"
    @Column(length = 10, columnDefinition = "varchar(10)")
    private Role role = Role.USER;

    private boolean verified;           // true after the email code is entered

    private boolean active = true;      // false = blocked by the admin

    private boolean demoAccount;        // sample users: no emails are sent to them

    private Double latitude;            // saved place, used for "SOS near you" alerts

    private Double longitude;

    @Column(length = 80)
    private String locationName;

    private LocalDateTime createdAt = LocalDateTime.now().withNano(0);

    // when the password was last changed or reset: login tokens made before this stop working
    private LocalDateTime passwordChangedAt;

    // Not used any more: wrong passwords are now counted per email + address in memory (LoginGuard).
    // The two columns stay so an existing MySQL table keeps working without a change.
    private int failedLogins;

    private LocalDateTime lockedUntil;

    public User() {
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isDemoAccount() { return demoAccount; }
    public void setDemoAccount(boolean demoAccount) { this.demoAccount = demoAccount; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getPasswordChangedAt() { return passwordChangedAt; }
    public void setPasswordChangedAt(LocalDateTime passwordChangedAt) { this.passwordChangedAt = passwordChangedAt; }

    public int getFailedLogins() { return failedLogins; }
    public void setFailedLogins(int failedLogins) { this.failedLogins = failedLogins; }

    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }

    // small helpers used in messages and checks
    public boolean isAdmin() { return role == Role.ADMIN; }

    public String getFirstName() {
        if (name == null) return "Someone";
        return name.trim().split(" ")[0];
    }
}
