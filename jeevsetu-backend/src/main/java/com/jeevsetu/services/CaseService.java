package com.jeevsetu.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.dto.Dtos.CaseDetailsDto;
import com.jeevsetu.dto.Dtos.CaseDto;
import com.jeevsetu.dto.Dtos.FlagResultDto;
import com.jeevsetu.dto.Dtos.SentDto;
import com.jeevsetu.dto.Dtos.ClinicDto;
import com.jeevsetu.dto.Dtos.UpdateDto;
import com.jeevsetu.dto.Forms;
import com.jeevsetu.dto.Forms.AtVetForm;
import com.jeevsetu.dto.Forms.CaseForm;
import com.jeevsetu.dto.Forms.CloseForm;
import com.jeevsetu.dto.Forms.FlagForm;
import com.jeevsetu.dto.Forms.SafeForm;
import com.jeevsetu.dto.Forms.UpdateForm;
import com.jeevsetu.models.Animal;
import com.jeevsetu.models.CaseFlag;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.Clinic;
import com.jeevsetu.models.CloseReason;
import com.jeevsetu.models.Problem;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.UpdateType;
import com.jeevsetu.models.Urgency;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseFlagRepository;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.ClinicRepository;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;

// Everything about an SOS: lists, the case page, sending an SOS and the help steps.
// Order of checks in every action: removed? -> right state? -> right person?
@Service
public class CaseService {

    private static final double ALERT_RADIUS_KM = 10;   // people this close get "New SOS near you"
    private static final int ALERT_MAX = 200;           // ... but at most the 200 nearest (a big city has thousands)
    private static final int MAX_OPEN_SOS = 5;
    private static final double CLINIC_SEARCH_KM = 50;  // look for the nearest clinics inside this box first
    // lists come one page at a time
    public static final int DEFAULT_PAGE_SIZE = 50;
    public static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_MY_SOS = 200;          // "My SOS" and "I'm helping" show the newest 200
    // "Any distance": a box around the whole Earth and a radius bigger than the Earth
    private static final double[] WHOLE_WORLD = { -90, 90, -180, 180 };
    private static final double ANY_DISTANCE_KM = 50_000;
    private static final double SAME_SPOT_KM = 0.1;     // "already reported here?": the same animal within 100 m ...
    private static final int SAME_SPOT_MINUTES = 60;    // ... in the last hour
    public static final String NEEDS_HELPER_AGAIN = "Needs a helper again: ";
    private static final int MAX_GOING = 2;             // one person can be on the way to 2 SOS at most

    // The helper must show a sign of life, else the SOS opens again by itself (CaseTimeoutJob):
    public static final int REACH_MINUTES = 60;         // reach within 60 minutes of "I'm going" ...
    private static final int REACH_MINUTES_MAX = 120;   // ... an update gives 60 more, but never past 2 hours in total
    private static final int AFTER_REACH_HOURS = 3;     // after "I've reached": mark safe / at vet / post an update within 3 hours ...
    private static final int AFTER_REACH_HOURS_MAX = 6; // ... and never past 6 hours in total

    // true only on the public online demo, where everybody shares the sample accounts (Try as User)
    @Value("${app.demo.show-code:false}")
    private boolean publicDemo;

    @Autowired
    private RescueCaseRepository caseRepository;

    @Autowired
    private CaseUpdateRepository updateRepository;

    @Autowired
    private CaseFlagRepository flagRepository;

    @Autowired
    private ClinicRepository clinicRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PhotoService photoService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CaseMapper mapper;

    // =====================================================================
    // Reading
    // =====================================================================

    // "ACTIVE" (default) = OPEN + GOING + AT_VET; "ALL" = every status; or one status
    public static List<CaseStatus> statusesFor(String status) {
        List<CaseStatus> list = new ArrayList<>();
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ACTIVE")) {
            list.add(CaseStatus.OPEN);
            list.add(CaseStatus.GOING);
            list.add(CaseStatus.AT_VET);
        } else if (status.equalsIgnoreCase("ALL")) {
            for (CaseStatus s : CaseStatus.values()) {
                list.add(s);
            }
        } else {
            list.add(parse(CaseStatus.class, status));
        }
        return list;
    }

    // "DOG" -> Animal.DOG; a wrong word -> 400 "Choose a valid option."
    public static <E extends Enum<E>> E parse(Class<E> type, String value) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Forms.MSG_OPTION);
        }
    }

    // lat and lng must come together; radius 1-500 km
    public static void checkPlace(Double lat, Double lng, Double radiusKm) {
        if ((lat == null) != (lng == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send both lat and lng.");
        }
        // written as "not inside the range", so NaN (not a number) fails too: every comparison with NaN is false
        if (lat != null && !(lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Forms.MSG_PLACE);
        }
        if (radiusKm != null && !(radiusKm >= 1 && radiusKm <= 500)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Radius must be 1-500 km.");
        }
    }

    // One page of a list: page 0 is the first. At most MAX_PAGE_SIZE rows, whatever the caller asks for,
    // so nobody (logged in or not) can make the server load and send the whole table.
    public static Pageable pageOf(Integer page, Integer size) {
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_PAGE_SIZE : size;
        if (p < 0 || s < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page starts at 0 and size at 1.");
        }
        return PageRequest.of(p, Math.min(s, MAX_PAGE_SIZE));
    }

    // Nearby lists show other people's SOS. Your own SOS are on Home and in "My SOS".
    // (The admin sees everything.) The same rule is used for the list and for the counts.
    // -1 = "nobody": no SOS is hidden (no user has the id -1).
    private Long hiddenReporterId(User viewer) {
        return viewer == null || viewer.isAdmin() ? -1L : viewer.getId();
    }

    // GET /api/cases. With lat/lng: EMERGENCY first, then the nearest. Without: the newest first.
    // The database does the filtering, the sorting and the page (RescueCaseRepository.findNear / findNewest).
    @Transactional(readOnly = true)
    public List<CaseDto> list(User viewer, Double lat, Double lng, String status, Double radiusKm, String animal,
            Integer page, Integer size) {
        checkPlace(lat, lng, radiusKm);
        List<CaseStatus> wanted = statusesFor(status);
        List<Animal> animals = (animal == null || animal.isBlank()) ? List.of(Animal.values()) : List.of(parse(Animal.class, animal));
        Pageable onePage = pageOf(page, size);

        List<RescueCase> result;
        if (lat == null) {
            result = caseRepository.findNewest(wanted, animals, hiddenReporterId(viewer), onePage);
        } else {
            double[] b = radiusKm == null ? WHOLE_WORLD : GeoUtil.box(lat, lng, radiusKm);
            result = caseRepository.findNear(wanted, animals, hiddenReporterId(viewer), lat, lng,
                    b[0], b[1], b[2], b[3], radiusKm == null ? ANY_DISTANCE_KM : radiusKm, onePage);
        }
        return mapper.cases(result, viewer, lat, lng);
    }

    // GET /api/cases/counts (numbers on the Nearby segments and the tab badge): one GROUP BY, no rows are loaded
    @Transactional(readOnly = true)
    public Map<String, Long> counts(User viewer, Double lat, Double lng, Double radiusKm) {
        checkPlace(lat, lng, radiusKm);
        List<Object[]> rows;
        if (lat == null || radiusKm == null) {
            rows = caseRepository.countByStatus(hiddenReporterId(viewer));
        } else {
            double[] b = GeoUtil.box(lat, lng, radiusKm);
            rows = caseRepository.countNearByStatus(hiddenReporterId(viewer), lat, lng, b[0], b[1], b[2], b[3], radiusKm);
        }
        Map<CaseStatus, Long> perStatus = perStatus(rows);
        Map<String, Long> body = new LinkedHashMap<>();
        body.put("open", perStatus.get(CaseStatus.OPEN));
        body.put("going", perStatus.get(CaseStatus.GOING));
        body.put("atVet", perStatus.get(CaseStatus.AT_VET));
        body.put("safe", perStatus.get(CaseStatus.SAFE));
        body.put("closed", perStatus.get(CaseStatus.CLOSED));
        return body;
    }

    // rows of [status, count] from a GROUP BY -> a map with every status in it (0 when there are none)
    public static Map<CaseStatus, Long> perStatus(List<Object[]> rows) {
        Map<CaseStatus, Long> map = new EnumMap<>(CaseStatus.class);
        for (CaseStatus s : CaseStatus.values()) {
            map.put(s, 0L);
        }
        for (Object[] row : rows) {
            map.put((CaseStatus) row[0], (Long) row[1]);
        }
        return map;
    }

    // GET /api/cases/my (removed ones too, so the reporter sees "Removed by admin"); the newest 200
    @Transactional(readOnly = true)
    public List<CaseDto> mine(User me) {
        return mapper.cases(caseRepository.findByReporterIdOrderByUpdatedAtDesc(me.getId(), PageRequest.of(0, MAX_MY_SOS)), me, null, null);
    }

    // GET /api/cases/helping
    @Transactional(readOnly = true)
    public List<CaseDto> helping(User me) {
        return mapper.cases(caseRepository.findByHelperIdAndRemovedFalseOrderByUpdatedAtDesc(me.getId(), PageRequest.of(0, MAX_MY_SOS)), me, null, null);
    }

    // GET /api/cases/{id}: the case, its timeline and the 3 nearest clinics
    @Transactional(readOnly = true)
    public CaseDetailsDto details(Long id, User viewer, Double lat, Double lng) {
        checkPlace(lat, lng, null);
        RescueCase c = load(id);
        if (c.isRemoved() && !(isReporter(c, viewer) || isAdmin(viewer))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "SOS not found.");
        }

        List<UpdateDto> updates = new ArrayList<>();
        for (CaseUpdate u : updateRepository.findByRescueCaseIdOrderByCreatedAtAscIdAsc(c.getId())) {
            updates.add(mapper.update(u, viewer));
        }

        return new CaseDetailsDto(mapper.caseDto(c, viewer, lat, lng), updates,
                nearestClinics(c.getLatitude(), c.getLongitude(), 3));
    }

    // the nearest clinics to a place, with the distance from that place.
    // First only the clinics inside a 50 km box; if that finds too few, all clinics.
    public List<ClinicDto> nearestClinics(double lat, double lng, int howMany) {
        double[] near = GeoUtil.box(lat, lng, CLINIC_SEARCH_KM);
        List<Clinic> clinics = new ArrayList<>(clinicRepository.findByLatitudeBetweenAndLongitudeBetween(near[0], near[1], near[2], near[3]));
        if (clinics.size() < howMany) {
            clinics = new ArrayList<>(clinicRepository.findAll());
        }
        clinics.sort((a, b) -> Double.compare(
                GeoUtil.distanceKm(lat, lng, a.getLatitude(), a.getLongitude()),
                GeoUtil.distanceKm(lat, lng, b.getLatitude(), b.getLongitude())));
        List<ClinicDto> result = new ArrayList<>();
        for (int i = 0; i < clinics.size() && i < howMany; i++) {
            result.add(mapper.clinic(clinics.get(i), lat, lng));
        }
        return result;
    }

    // GET /api/stats (public numbers, removed SOS not counted): one GROUP BY for all the SOS numbers
    public Map<String, Long> stats() {
        Map<CaseStatus, Long> perStatus = perStatus(caseRepository.countByStatus(-1L));
        long total = 0;
        for (long n : perStatus.values()) {
            total += n;
        }
        Map<String, Long> body = new LinkedHashMap<>();
        body.put("needHelp", perStatus.get(CaseStatus.OPEN));
        body.put("beingHelped", perStatus.get(CaseStatus.GOING) + perStatus.get(CaseStatus.AT_VET));
        body.put("safe", perStatus.get(CaseStatus.SAFE));
        body.put("closed", perStatus.get(CaseStatus.CLOSED));
        body.put("total", total);
        body.put("users", userRepository.count());
        return body;
    }

    // =====================================================================
    // Sending an SOS
    // =====================================================================

    // POST /api/cases
    @Transactional
    public SentDto create(User me, CaseForm form, MultipartFile photo) {
        Animal animal = parse(Animal.class, form.animal());
        String animalOther = null;
        if (animal == Animal.OTHER) {
            if (form.animalOther() == null || !form.animalOther().matches(Forms.ANIMAL_OTHER)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Forms.MSG_ANIMAL_OTHER);
            }
            animalOther = form.animalOther();
        }

        // Lock my own user row until this SOS is saved. If I send several SOS at the same moment they now
        // go one after the other, so the "5 open SOS" count below can't be passed by sending them together.
        userRepository.lockById(me.getId());
        long openNow = caseRepository.countByReporterIdAndStatusAndRemovedFalse(me.getId(), CaseStatus.OPEN);
        if (openNow >= MAX_OPEN_SOS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have 5 open SOS. Close one first.");
        }

        // "Someone already reported this": the same animal within 100 m in the last hour.
        // The SOS is still sent (two people may see two animals); the app only offers "open that one".
        Long similarId = null;
        double[] spot = GeoUtil.box(form.latitude(), form.longitude(), SAME_SPOT_KM);
        for (RescueCase other : caseRepository.findByRemovedFalseAndStatusInAndLatitudeBetweenAndLongitudeBetween(
                statusesFor("ACTIVE"), spot[0], spot[1], spot[2], spot[3])) {
            if (other.getAnimal() == animal && other.getCreatedAt().isAfter(now().minusMinutes(SAME_SPOT_MINUTES))) {
                similarId = other.getId();
                break;
            }
        }

        Long photoId = photoService.save(photo, me.getId());       // null when there is no photo

        RescueCase c = new RescueCase();
        c.setAnimal(animal);
        c.setAnimalOther(animalOther);
        c.setProblem(parse(Problem.class, form.problem()));
        c.setUrgency(parse(Urgency.class, form.urgency()));
        c.setStatus(CaseStatus.OPEN);
        c.setNote(form.note());
        c.setAddress(form.address());
        c.setLandmark(form.landmark());
        c.setCity(form.city() != null ? form.city() : me.getCity());
        c.setLatitude(form.latitude());
        c.setLongitude(form.longitude());
        c.setPhotoId(photoId);
        c.setReporter(me);
        caseRepository.save(c);

        addStatusLine(c, me, "SOS sent");

        // tell people near this place. (The admin's bell is kept for things to act on, like fake reports:
        // the admin sees new SOS on the dashboard, and gets this alert only when they are near, like anyone.)
        int alerted = alertNearby(c, "New SOS near you: ", null);

        // similarId null = nobody reported the same animal at this spot in the last hour
        return new SentDto(mapper.caseDto(c, me, null, null), alerted, similarId);
    }

    // Tells the people whose saved place is within 10 km of the SOS:
    // "<start><title> · <Emergency / Needs help>, <landmark, city> (x km)", e.g.
    // "New SOS near you: Dog · Bleeding · Emergency, Near Talao Pali, Thane (1.2 km)".
    // Not the reporter and not "skip" (the helper who just left). Returns how many people were told.
    //  1) the database gives only [id, latitude, longitude] of the users inside a box around the SOS
    //  2) the exact km is checked here, the nearest come first, and at most ALERT_MAX people are told
    //  3) all the notifications are saved in one batch (NotificationService.notifyMany)
    public int alertNearby(RescueCase c, String start, User skip) {
        double[] b = GeoUtil.box(c.getLatitude(), c.getLongitude(), ALERT_RADIUS_KM);
        List<double[]> near = new ArrayList<>();            // { user id, km }
        for (Object[] row : userRepository.findPlacesInBox(b[0], b[1], b[2], b[3])) {
            Long id = (Long) row[0];
            if (id.equals(c.getReporter().getId()) || (skip != null && id.equals(skip.getId()))) {
                continue;
            }
            double km = GeoUtil.distanceKm((Double) row[1], (Double) row[2], c.getLatitude(), c.getLongitude());
            if (km <= ALERT_RADIUS_KM) {
                near.add(new double[] { id, km });
            }
        }
        near.sort((x, y) -> Double.compare(x[1], y[1]));    // the nearest first
        // what and where, so the alert can be judged without opening it
        String what = start + c.getTitle() + " · " + (c.getUrgency() == Urgency.EMERGENCY ? "Emergency" : "Needs help");
        String place = c.getLandmark() != null && c.getCity() != null ? c.getLandmark() + ", " + c.getCity()
                : c.getLandmark() != null ? c.getLandmark() : c.getCity();
        if (place != null) {
            what = what + ", " + place;
        }
        List<Long> ids = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        for (int i = 0; i < near.size() && i < ALERT_MAX; i++) {
            ids.add((long) near.get(i)[0]);
            messages.add(what + " (" + GeoUtil.round1(near.get(i)[1]) + " km)");
        }
        notificationService.notifyMany(ids, messages, link(c));
        return ids.size();
    }

    // "Needs a helper again" after a release by hand: sent only once per SOS (see RescueCase.alertedAgain)
    private void alertAgainOnce(RescueCase c, User oldHelper) {
        if (!c.isAlertedAgain()) {
            c.setAlertedAgain(true);
            alertNearby(c, NEEDS_HELPER_AGAIN, oldHelper);
        }
    }

    // =====================================================================
    // Help steps
    // =====================================================================

    // PUT /api/cases/{id}/help: "I'm going to help"
    @Transactional
    public CaseDto help(Long id, User me) {
        RescueCase c = loadActive(id);
        if (c.getStatus() != CaseStatus.OPEN || c.getHelper() != null) {
            if (isHelper(c, me)) {
                throw conflict("You are already helping this SOS.");     // e.g. pressed twice on two phones
            }
            throw conflict(stateMessage(c));
        }
        if (isReporter(c, me)) {
            throw forbidden("You reported this SOS, so you can't be the helper.");
        }
        // One person can't "take" every SOS: at most 2 on the way at the same time.
        // (Not for the shared sample accounts on the public demo, or one visitor would block the next.)
        boolean sharedSample = publicDemo && me.isDemoAccount();
        if (!sharedSample
                && caseRepository.countByHelperIdAndStatusAndReachedFalseAndRemovedFalse(me.getId(), CaseStatus.GOING) >= MAX_GOING) {
            throw conflict("You are already going to 2 SOS. Reach one first, or tap I can't go anymore on one.");
        }
        LocalDateTime now = now();
        c.setHelper(me);
        c.setStatus(CaseStatus.GOING);
        c.setReached(false);
        c.setGoingAt(now);
        c.setReleaseAt(nextRelease(c, now));
        c.setUpdatedAt(now);
        addStatusLine(c, me, me.getFirstName() + " is going to help");
        notificationService.notify(c.getReporter(), me.getFirstName() + " is going to help your " + c.getTitle() + " SOS.", link(c));
        return mapper.caseDto(c, me, null, null);
    }

    // PUT /api/cases/{id}/reached: "I've reached"
    @Transactional
    public CaseDto reached(Long id, User me) {
        RescueCase c = loadActive(id);
        if (c.getStatus() != CaseStatus.GOING) {
            throw conflict(stateMessage(c));
        }
        if (!isHelper(c, me)) {
            throw forbidden("Only the helper can do this.");
        }
        if (c.isReached()) {
            throw conflict("You already marked that you reached.");
        }
        LocalDateTime now = now();
        c.setReached(true);
        c.setReachedAt(now);
        c.setReleaseAt(nextRelease(c, now));
        c.setUpdatedAt(now);
        addStatusLine(c, me, me.getFirstName() + " reached the spot");
        notificationService.notify(c.getReporter(), me.getFirstName() + " reached your " + c.getTitle() + " SOS.", link(c));
        return mapper.caseDto(c, me, null, null);
    }

    // PUT /api/cases/{id}/release: the SOS is open again for other helpers.
    //   the helper:            "I can't go anymore"
    //   the reporter or admin: "the helper did not come" (so an SOS is never stuck with a helper who vanished)
    @Transactional
    public CaseDto release(Long id, User me) {
        RescueCase c = loadActive(id);
        if (c.getStatus() != CaseStatus.GOING) {
            throw conflict(stateMessage(c));
        }
        User helper = c.getHelper();
        if (isHelper(c, me)) {
            reopen(c, me, me.getFirstName() + " can't go anymore. The SOS is open again");
            notificationService.notify(c.getReporter(),
                    me.getFirstName() + " can't go to your " + c.getTitle() + " SOS anymore. It is open again.", link(c));
            alertAgainOnce(c, helper);
        } else if (isReporter(c, me) || me.isAdmin()) {
            String who = me.isAdmin() && !isReporter(c, me) ? "The admin" : me.getFirstName();
            reopen(c, me, who + " says the helper did not come. The SOS is open again");
            notificationService.notify(helper, "The " + c.getTitle() + " SOS is open for other helpers again: "
                    + who + " says you did not come.", link(c));
            if (!isReporter(c, me)) {
                notificationService.notify(c.getReporter(), "Your " + c.getTitle() + " SOS is open again for other helpers.", link(c));
            }
            alertAgainOnce(c, helper);
        } else {
            throw forbidden("Only the helper or the reporter can do this.");
        }
        return mapper.caseDto(c, me, null, null);
    }

    // GOING -> OPEN again, with one line in the timeline. The one place that clears the helper:
    // used by release(), by CaseTimeoutJob (helper went quiet) and by AdminService (helper was blocked).
    // The caller sends the notifications, because each case has its own words.
    public void reopen(RescueCase c, User lineUser, String timelineText) {
        c.setHelper(null);
        c.setReached(false);
        c.setGoingAt(null);
        c.setReachedAt(null);
        c.setReleaseAt(null);
        c.setStatus(CaseStatus.OPEN);
        c.setUpdatedAt(now());
        addStatusLine(c, lineUser, timelineText);
    }

    // When the SOS opens again by itself if nothing more is heard from the helper.
    // Before reaching: 60 minutes from now, but never later than 2 hours after "I'm going".
    // After reaching: 3 hours from now, but never later than 6 hours after "I've reached".
    private LocalDateTime nextRelease(RescueCase c, LocalDateTime now) {
        LocalDateTime next = c.isReached() ? now.plusHours(AFTER_REACH_HOURS) : now.plusMinutes(REACH_MINUTES);
        LocalDateTime last = c.isReached() ? c.getReachedAt().plusHours(AFTER_REACH_HOURS_MAX)
                : c.getGoingAt().plusMinutes(REACH_MINUTES_MAX);
        return next.isBefore(last) ? next : last;
    }

    // PUT /api/cases/{id}/at-vet: "I took it to a vet"
    @Transactional
    public CaseDto atVet(Long id, User me, AtVetForm form) {
        RescueCase c = loadActive(id);
        if (c.getStatus() != CaseStatus.GOING) {
            throw conflict(stateMessage(c));
        }
        if (!c.isReached()) {
            throw conflict("Tap \"I've reached\" first.");
        }
        if (!isHelper(c, me)) {
            throw forbidden("Only the helper can do this.");
        }
        // exactly one: a clinic from the list OR a typed name
        boolean hasId = form.clinicId() != null;
        boolean hasName = form.clinicOther() != null;
        if (hasId == hasName) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pick a clinic or type its name.");
        }
        String clinicName;
        if (hasId) {
            Clinic clinic = clinicRepository.findById(form.clinicId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Clinic not found."));
            c.setClinic(clinic);
            c.setClinicOther(null);
            clinicName = clinic.getName();
        } else {
            c.setClinic(null);
            c.setClinicOther(form.clinicOther());
            clinicName = form.clinicOther();
        }
        LocalDateTime now = now();
        c.setStatus(CaseStatus.AT_VET);
        c.setAtVetAt(now);
        c.setUpdatedAt(now);
        addStatusLine(c, me, "Taken to " + clinicName);
        notificationService.notify(c.getReporter(), me.getFirstName() + " took your " + c.getTitle() + " SOS to " + clinicName + ".", link(c));
        return mapper.caseDto(c, me, null, null);
    }

    // PUT /api/cases/{id}/safe: "It's safe now" (reporter, helper or admin)
    @Transactional
    public CaseDto safe(Long id, User me, SafeForm form) {
        RescueCase c = loadActive(id);
        if (c.getStatus() != CaseStatus.GOING && c.getStatus() != CaseStatus.AT_VET) {
            if (c.getStatus() == CaseStatus.OPEN) {
                throw conflict("Nobody is helping yet. Close the SOS if it is not needed.");
            }
            throw conflict(stateMessage(c));
        }
        if (!isReporter(c, me) && !isHelper(c, me) && !me.isAdmin()) {
            throw forbidden("Only the reporter or the helper can do this.");
        }
        LocalDateTime now = now();
        c.setStatus(CaseStatus.SAFE);
        c.setSafeAt(now);
        c.setSafeNote(form == null ? null : form.note());
        c.setUpdatedAt(now);
        addStatusLine(c, me, "Marked safe by " + me.getFirstName());

        // tell the other people on this SOS (not the person who pressed the button)
        if (!isReporter(c, me)) {
            notificationService.notify(c.getReporter(), me.getFirstName() + " marked your " + c.getTitle() + " SOS safe.", link(c));
        }
        if (c.getHelper() != null && !isHelper(c, me)) {
            notificationService.notify(c.getHelper(), "The " + c.getTitle() + " SOS you helped is marked safe. Thank you!", link(c));
        }
        return mapper.caseDto(c, me, null, null);
    }

    // PUT /api/cases/{id}/close: the reporter (or admin) closes an OPEN SOS
    @Transactional
    public CaseDto close(Long id, User me, CloseForm form) {
        RescueCase c = loadActive(id);
        if (c.getStatus() != CaseStatus.OPEN) {
            if (c.getStatus() == CaseStatus.GOING || c.getStatus() == CaseStatus.AT_VET) {
                throw conflict("Someone is helping, so this SOS can't be closed. Mark it safe instead.");
            }
            throw conflict(stateMessage(c));
        }
        if (!isReporter(c, me) && !me.isAdmin()) {
            throw forbidden("Only the reporter can do this.");
        }
        CloseReason reason = parse(CloseReason.class, form.reason());
        LocalDateTime now = now();
        c.setStatus(CaseStatus.CLOSED);
        c.setCloseReason(reason);
        c.setClosedAt(now);
        c.setUpdatedAt(now);
        addStatusLine(c, me, "SOS closed: " + reason.getLabel());
        if (!isReporter(c, me)) {
            notificationService.notify(c.getReporter(), "The admin closed your " + c.getTitle() + " SOS.", link(c));
        }
        return mapper.caseDto(c, me, null, null);
    }

    // POST /api/cases/{id}/updates: a text (and maybe a photo) in the timeline
    @Transactional
    public UpdateDto addUpdate(Long id, User me, UpdateForm form, MultipartFile photo) {
        RescueCase c = loadActive(id);
        if (c.getStatus() == CaseStatus.SAFE || c.getStatus() == CaseStatus.CLOSED) {
            throw conflict(stateMessage(c));
        }
        // Only people who are part of this SOS can write in its timeline: the reporter, the helper
        // (now or earlier: they have a line here already) and the admin. A stranger can't.
        boolean partOfIt = isReporter(c, me) || isHelper(c, me) || me.isAdmin()
                || updateRepository.existsByRescueCaseIdAndUserId(c.getId(), me.getId());
        if (!partOfIt) {
            throw forbidden("Only the reporter, the helper or the admin can post an update here.");
        }
        // "last change" time, saved with a plain UPDATE (see RescueCaseRepository.touch) and BEFORE the new
        // timeline row: on MySQL, inserting the child row first makes two writers wait for each other (deadlock)
        LocalDateTime now = now();
        caseRepository.touch(c.getId(), now);
        // an update from the helper counts as "still on it": the automatic release moves later
        if (isHelper(c, me) && c.getStatus() == CaseStatus.GOING) {
            caseRepository.moveRelease(c.getId(), nextRelease(c, now));
        }
        CaseUpdate update = new CaseUpdate(c, me, form.text(), UpdateType.UPDATE);
        update.setPhotoId(photoService.save(photo, c.getReporter().getId()));
        updateRepository.save(update);

        String message = me.getFirstName() + " posted an update on the " + c.getTitle() + " SOS.";
        if (!isReporter(c, me)) {
            notificationService.notify(c.getReporter(), message, link(c));
        }
        if (c.getHelper() != null && !isHelper(c, me)) {
            notificationService.notify(c.getHelper(), message, link(c));
        }
        return mapper.update(update, me);
    }

    // DELETE /api/cases/{id}/updates/{updateId}: the writer deletes their own update, the admin any update
    // (abusive words or a wrong photo). Status lines stay: they are the history of the SOS.
    @Transactional
    public Map<String, String> deleteUpdate(Long id, Long updateId, User me) {
        CaseUpdate update = updateRepository.findById(updateId).orElse(null);
        if (update == null || !update.getRescueCase().getId().equals(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Update not found.");
        }
        if (update.getType() != UpdateType.UPDATE) {
            throw conflict("This line is part of the SOS history and can't be deleted.");
        }
        if (!CaseMapper.canDelete(update, me)) {
            throw forbidden("Only the person who wrote this update or the admin can delete it.");
        }
        if (publicDemo && update.isDemo()) {
            throw forbidden(AdminService.DEMO_PROTECTED);       // sample data stays for the next visitor
        }
        User writer = update.getUser();
        RescueCase c = update.getRescueCase();
        Long photoId = update.getPhotoId();
        updateRepository.delete(update);
        photoService.delete(photoId);
        if (writer != null && !writer.getId().equals(me.getId())) {
            notificationService.notify(writer, "The admin removed your update on the " + c.getTitle() + " SOS.", link(c));
        }
        return Map.of("message", "Update deleted.");
    }

    // POST /api/cases/{id}/flag: "Report as fake" (one per person)
    @Transactional
    public FlagResultDto flag(Long id, User me, FlagForm form) {
        RescueCase c = loadActive(id);
        if (isReporter(c, me)) {
            throw forbidden("You reported this SOS, so you can't report it as fake.");
        }
        if (me.isAdmin()) {
            throw forbidden("The admin checks reports and can't send one.");
        }
        if (c.isReviewed()) {
            throw conflict("The admin already checked this SOS.");
        }
        if (flagRepository.existsByRescueCaseIdAndUserId(c.getId(), me.getId())) {
            throw conflict("You already reported this SOS.");
        }
        // count first (one UPDATE, no @Version change), then the flag row. If the row turns out to be
        // a duplicate, the whole transaction is undone, so the count stays right.
        caseRepository.addFlag(c.getId());
        flagRepository.save(new CaseFlag(c, me, form == null ? null : form.reason()));
        notificationService.notifyAdmins("An SOS was reported as fake: " + c.getTitle() + " (" + c.getCode() + ").", link(c));

        return new FlagResultDto("Thanks. The admin will check this SOS.", 0);     // the real count is only for the admin
    }

    // =====================================================================
    // Small helpers
    // =====================================================================

    public RescueCase load(Long id) {
        return caseRepository.findWithPeopleById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SOS not found."));
    }

    // the SOS must not be hidden by the admin
    private RescueCase loadActive(Long id) {
        RescueCase c = load(id);
        if (c.isRemoved()) {
            throw conflict("This SOS was removed by the admin.");
        }
        return c;
    }

    private void addStatusLine(RescueCase c, User user, String text) {
        updateRepository.save(new CaseUpdate(c, user, text, UpdateType.STATUS));
    }

    // a plain reason why an action is not allowed right now, with the helper's first name when there is one
    // ("Amit is already going to help. Thank you!")
    String stateMessage(RescueCase c) {
        String helper = c.getHelper() == null ? null : c.getHelper().getFirstName();
        switch (c.getStatus()) {
            case OPEN:
                return "Nobody is going to help yet.";
            case GOING:
                return helper == null ? "Someone is already going to help. Thank you!"
                        : helper + " is already going to help. Thank you!";
            case AT_VET:
                return helper == null ? "This SOS is already at the vet."
                        : helper + " already took it to the vet. Thank you!";
            case SAFE:
                return "This animal is already safe. Thank you!";
            default:
                return "This SOS is closed.";
        }
    }

    private boolean isReporter(RescueCase c, User user) {
        return user != null && c.getReporter() != null && c.getReporter().getId().equals(user.getId());
    }

    private boolean isHelper(RescueCase c, User user) {
        return user != null && c.getHelper() != null && c.getHelper().getId().equals(user.getId());
    }

    private boolean isAdmin(User user) {
        return user != null && user.isAdmin();
    }

    private String link(RescueCase c) {
        return "/case/" + c.getId();
    }

    private LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException forbidden(String message) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
    }
}
