package com.jeevsetu.services;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.jeevsetu.dto.Dtos.CaseDto;
import com.jeevsetu.dto.Dtos.ClinicDto;
import com.jeevsetu.dto.Dtos.ClinicRef;
import com.jeevsetu.dto.Dtos.ContactDto;
import com.jeevsetu.dto.Dtos.HelplineDto;
import com.jeevsetu.dto.Dtos.PersonDto;
import com.jeevsetu.dto.Dtos.UpdateDto;
import com.jeevsetu.dto.Dtos.UserDto;
import com.jeevsetu.models.Animal;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.Clinic;
import com.jeevsetu.models.Helpline;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.UpdateType;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseFlagRepository;

// Turns database rows into the JSON shapes of docs/API.md.
// Public data only: reporter and helper are sent as { id, name }, never email or phone.
// The one exception is "contact": the reporter and the helper see each other's phone while the rescue is on.
@Component
public class CaseMapper {

    // Wild animals: the app says "keep a distance, call the forest department"
    private static final String[] WILD_WORDS = { "snake", "cobra", "python", "viper", "peacock", "peahen", "owl", "deer",
            "fox", "jackal", "leopard", "tiger", "bear", "wolf", "hyena", "crocodile", "boar", "elephant",
            "eagle", "vulture", "hawk", "porcupine", "mongoose", "lizard", "civet", "langur" };

    @Autowired
    private CaseFlagRepository caseFlagRepository;

    // ---------- people ----------

    public PersonDto person(User user) {
        if (user == null) {
            return null;
        }
        return new PersonDto(user.getId(), user.getName());
    }

    public UserDto user(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getCity(), u.getAddress(),
                u.getRole().name(), u.getLatitude(), u.getLongitude(), u.getLocationName(),
                u.isActive(), u.getCreatedAt());
    }

    // ---------- SOS ----------

    public static boolean isWild(RescueCase c) {
        if (c.getAnimal() == Animal.MONKEY) {
            return true;
        }
        if (c.getAnimal() == Animal.OTHER && c.getAnimalOther() != null) {
            // compare word by word, so "Guinea fowl" does not match "owl"
            String[] words = c.getAnimalOther().toLowerCase().split(" ");
            for (String word : words) {
                for (String wild : WILD_WORDS) {
                    if (word.equals(wild) || word.equals(wild + "s")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ids of the SOS this viewer reported as fake (empty for guests)
    public Set<Long> flaggedIds(User viewer) {
        if (viewer == null) {
            return new HashSet<>();
        }
        return new HashSet<>(caseFlagRepository.findCaseIdsFlaggedBy(viewer.getId()));
    }

    // many SOS at once (the flag list is read only once)
    public List<CaseDto> cases(List<RescueCase> list, User viewer, Double lat, Double lng) {
        Set<Long> flagged = flaggedIds(viewer);
        List<CaseDto> result = new ArrayList<>();
        for (RescueCase c : list) {
            result.add(caseDto(c, viewer, flagged, lat, lng));
        }
        return result;
    }

    public CaseDto caseDto(RescueCase c, User viewer, Double lat, Double lng) {
        return caseDto(c, viewer, flaggedIds(viewer), lat, lng);
    }

    public CaseDto caseDto(RescueCase c, User viewer, Set<Long> flagged, Double lat, Double lng) {
        boolean admin = viewer != null && viewer.isAdmin();

        String photoUrl = c.getPhotoId() == null ? null : "/api/photos/" + c.getPhotoId();
        ClinicRef clinic = c.getClinic() == null ? null : new ClinicRef(c.getClinic().getId(), c.getClinic().getName());
        String closeReason = c.getCloseReason() == null ? null : c.getCloseReason().name();

        return new CaseDto(
                c.getId(), c.getCode(),
                c.getAnimal().name(), c.getAnimalOther(), c.getAnimalName(),
                c.getProblem().name(), c.getTitle(), c.getUrgency().name(), c.getStatus().name(), isWild(c),
                c.getNote(), c.getAddress(), c.getLandmark(), c.getCity(),
                c.getLatitude(), c.getLongitude(), photoUrl,
                person(c.getReporter()), person(c.getHelper()), c.isReached(),
                clinic, c.getClinicOther(), closeReason, c.getSafeNote(),
                c.isRemoved(), c.getRemovedReason(),
                admin ? c.getFlagCount() : 0,           // only the admin sees the real count
                flagged.contains(c.getId()), c.isReviewed(),
                c.isDemo(), GeoUtil.distanceOrNull(lat, lng, c.getLatitude(), c.getLongitude()),
                c.getCreatedAt(), c.getUpdatedAt(), c.getGoingAt(), c.getReachedAt(),
                c.getAtVetAt(), c.getSafeAt(), c.getClosedAt(),
                contact(c, viewer),
                // sample SOS are never released automatically, so they show no time
                c.getStatus() == CaseStatus.GOING && !c.isDemo() ? c.getReleaseAt() : null);
    }

    // The reporter gets the helper's name and phone, the helper gets the reporter's,
    // only while the rescue is going on (GOING or AT_VET). Everyone else (and every other status) gets null.
    public ContactDto contact(RescueCase c, User viewer) {
        boolean rescueOn = c.getStatus() == CaseStatus.GOING || c.getStatus() == CaseStatus.AT_VET;
        User reporter = c.getReporter();
        User helper = c.getHelper();
        if (viewer == null || !rescueOn || reporter == null || helper == null || c.isRemoved()) {
            return null;
        }
        if (viewer.getId().equals(reporter.getId())) {
            return new ContactDto("helper", helper.getName(), helper.getPhone());
        }
        if (viewer.getId().equals(helper.getId())) {
            return new ContactDto("reporter", reporter.getName(), reporter.getPhone());
        }
        return null;
    }

    public UpdateDto update(CaseUpdate u, User viewer) {
        String photoUrl = u.getPhotoId() == null ? null : "/api/photos/" + u.getPhotoId();
        return new UpdateDto(u.getId(), person(u.getUser()), u.getText(), photoUrl, u.getType().name(), u.getCreatedAt(),
                canDelete(u, viewer));
    }

    // A person's own update, or any update for the admin. Never a STATUS line ("Amit is going to help"):
    // those are the history of the SOS.
    public static boolean canDelete(CaseUpdate u, User viewer) {
        if (viewer == null || u.getType() != UpdateType.UPDATE) {
            return false;
        }
        boolean mine = u.getUser() != null && u.getUser().getId().equals(viewer.getId());
        return mine || viewer.isAdmin();
    }

    // ---------- clinics and helplines ----------

    public ClinicDto clinic(Clinic c, Double lat, Double lng) {
        return new ClinicDto(c.getId(), c.getName(), c.getType().name(), c.getArea(), c.getAddress(), c.getCity(),
                c.getPhone(), c.getLatitude(), c.getLongitude(), c.isOpen24h(), c.isDemo(),
                GeoUtil.distanceOrNull(lat, lng, c.getLatitude(), c.getLongitude()));
    }

    public HelplineDto helpline(Helpline h) {
        return new HelplineDto(h.getId(), h.getName(), h.getKind().name(), h.getCity(), h.getPhone(), h.isDemo());
    }
}
