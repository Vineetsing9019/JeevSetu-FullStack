package com.jeevsetu.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonProperty;

// What the API sends back to React (the JSON shapes in docs/API.md section 2).
// We never send the database objects themselves, so passwords and private details can't leak.
public class Dtos {

    // 2.1 Only sent to the user themself or to the admin
    public record UserDto(
            Long id, String name, String email, String phone, String city, String address,
            String role, Double latitude, Double longitude, String locationName,
            boolean active, LocalDateTime createdAt) {
    }

    // Admin's users list: UserDto + two counts
    public record AdminUserDto(
            Long id, String name, String email, String phone, String city, String address,
            String role, Double latitude, Double longitude, String locationName,
            boolean active, LocalDateTime createdAt, int reports, int helped,
            boolean verified) {     // false = signed up but never entered the email code
    }

    // 2.2 The only user data shown on public screens: id and name
    public record PersonDto(Long id, String name) {
    }

    // small clinic object inside a CaseDto
    public record ClinicRef(Long id, String name) {
    }

    // 2.3 One SOS
    public record CaseDto(
            Long id, String code,
            String animal, String animalOther, String animalName,
            String problem, String title, String urgency, String status, boolean wild,
            String note, String address, String landmark, String city,
            Double latitude, Double longitude, String photoUrl,
            PersonDto reporter, PersonDto helper, boolean reached,
            ClinicRef clinic, String clinicOther, String closeReason, String safeNote,
            boolean removed, String removedReason, int flagCount, boolean flaggedByMe, boolean reviewed,
            boolean demo, Double distanceKm,
            LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime goingAt, LocalDateTime reachedAt,
            LocalDateTime atVetAt, LocalDateTime safeAt, LocalDateTime closedAt,
            ContactDto contact,
            // only while someone is going: when the SOS opens again by itself if the helper goes quiet (else null)
            LocalDateTime releaseAt) {
    }

    // Inside a CaseDto: the other person's name and phone, so the reporter and the helper can call or WhatsApp.
    // role = "helper" (sent to the reporter) or "reporter" (sent to the helper). Everyone else gets null.
    public record ContactDto(String role, String name, String phone) {
    }

    // 2.4 One line in the timeline
    // canDelete = the person asking may delete this line (their own update, or any update for the admin)
    public record UpdateDto(Long id, PersonDto user, String text, String photoUrl, String type, LocalDateTime createdAt,
            boolean canDelete) {
    }

    // GET /api/cases/{id}: the SOS, its timeline and the 3 nearest clinics.
    // "case" is a Java keyword, so the field is called sos here and named "case" in the JSON.
    public record CaseDetailsDto(@JsonProperty("case") CaseDto sos, java.util.List<UpdateDto> updates,
            java.util.List<ClinicDto> nearClinics) {
    }

    // POST /api/cases: the new SOS, how many people nearby were told, and (or null) the id of an SOS
    // about the same animal at the same spot in the last hour
    public record SentDto(@JsonProperty("case") CaseDto sos, int alerted, Long similarId) {
    }

    // POST /api/cases/{id}/flag (flagCount is always 0 here: the real count is only for the admin)
    public record FlagResultDto(String message, int flagCount) {
    }

    // 2.5
    public record ClinicDto(
            Long id, String name, String type, String area, String address, String city, String phone,
            Double latitude, Double longitude, boolean open24h, boolean demo, Double distanceKm) {
    }

    // 2.6
    public record HelplineDto(Long id, String name, String kind, String city, String phone, boolean demo) {
    }

    // 2.7
    // caseStatus = the status NOW of the SOS this notification opens (OPEN, GOING ...), or null when it links to no SOS
    public record NotificationDto(Long id, String message, String link, boolean seen, LocalDateTime createdAt,
            String caseStatus) {
    }

    // 2.8 Sent after login / verify
    public record AuthResponse(String token, UserDto user) {
    }

    // GET /api/admin/cases/{id}/flags
    public record FlagDto(PersonDto user, String reason, LocalDateTime createdAt) {
    }
}
