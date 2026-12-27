package com.jeevsetu;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.jeevsetu.models.Animal;
import com.jeevsetu.models.CaseFlag;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.Clinic;
import com.jeevsetu.models.ClinicType;
import com.jeevsetu.models.CloseReason;
import com.jeevsetu.models.Helpline;
import com.jeevsetu.models.HelplineKind;
import com.jeevsetu.models.Notification;
import com.jeevsetu.models.Problem;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.Role;
import com.jeevsetu.models.UpdateType;
import com.jeevsetu.models.Urgency;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseFlagRepository;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.ClinicRepository;
import com.jeevsetu.repositories.HelplineRepository;
import com.jeevsetu.repositories.NotificationRepository;
import com.jeevsetu.repositories.OtpCodeRepository;
import com.jeevsetu.repositories.PhotoRepository;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;
import com.jeevsetu.services.DirectoryCache;
import com.jeevsetu.services.GeoUtil;
import com.jeevsetu.services.PhotoService;

// Fills an empty database with sample data the first time the app starts (docs/PLAN.md section 5).
// Only when app.seed-demo-data=true (your PC and the online demo). Set it to false for a real launch,
// so no sample accounts with known passwords are made.
// All times are "now minus N hours", so the app always looks fresh.
// Until this is done, every /api call answers 503 (see WebConfig).
@Component
public class DemoData implements CommandLineRunner {

    // true when the sample data is ready (read by WebConfig and /api/ping)
    public static volatile boolean ready = false;

    // SLF4J logger: every line gets the time, the level (INFO / WARN / ERROR), this class and the request id
    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    @Autowired private UserRepository userRepository;
    @Autowired private RescueCaseRepository caseRepository;
    @Autowired private CaseUpdateRepository updateRepository;
    @Autowired private CaseFlagRepository flagRepository;
    @Autowired private ClinicRepository clinicRepository;
    @Autowired private HelplineRepository helplineRepository;
    @Autowired private DirectoryCache directory;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PhotoService photoService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.seed-demo-data:false}")
    private boolean seedDemoData;

    // runs code inside one transaction: all the sample data is saved, or none of it
    @Autowired private TransactionTemplate transactionTemplate;

    // true only on the public online demo: every night the sample data is put back (see nightlyReset)
    @Value("${app.demo.nightly-reset:false}")
    private boolean nightlyResetOn;

    @Autowired private OtpCodeRepository otpCodeRepository;
    @Autowired private PhotoRepository photoRepository;

    private LocalDateTime now = LocalDateTime.now().withNano(0);
    private final Map<String, Long> photos = new HashMap<>();
    private final Clinic[] clinics = new Clinic[16];        // clinics[1] .. clinics[15]

    @Override
    public void run(String... args) {
        if (!seedDemoData || userRepository.count() > 0) {
            ready = true;
            return;         // sample data is turned off, or the data is already there
        }
        try {
            // One transaction, so each SOS stays "managed" while we change it several times
            // (needed because of the @Version number check in RescueCase)
            transactionTemplate.executeWithoutResult(status -> addEverything());
            log.info("Sample data ready (see README.md for the demo logins).");   // never log a password
        } catch (Exception e) {
            log.error("Could not add the sample data", e);
        }
        ready = true;
    }

    private void addEverything() {
        now = LocalDateTime.now().withNano(0);      // "N hours ago" counts from this moment
        photos.clear();
        addClinics();
        addHelplines();
        addPhotos();
        addUsersAndCases();
    }

    // Public demo only: every night at 3:30 am (India time) everything visitors changed is thrown away
    // and the fresh sample data is added again, so the next visitor sees the same clean app.
    // (The free server also restarts with fresh data whenever it wakes up after sleeping.)
    // While this runs (a second or two) the API answers 503 "starting up" (WebConfig).
    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Kolkata")
    public void nightlyReset() {
        if (!nightlyResetOn || !seedDemoData) {
            return;
        }
        ready = false;
        try {
            transactionTemplate.executeWithoutResult(status -> {
                // children first, so no foreign key points to a deleted row
                notificationRepository.deleteAllInBatch();
                flagRepository.deleteAllInBatch();
                updateRepository.deleteAllInBatch();
                caseRepository.deleteAllInBatch();
                otpCodeRepository.deleteAllInBatch();
                userRepository.deleteAllInBatch();
                clinicRepository.deleteAllInBatch();
                helplineRepository.deleteAllInBatch();
                photoRepository.deleteAllInBatch();
                addEverything();
            });
            log.info("Nightly demo reset done.");
        } catch (Exception e) {
            log.error("Nightly demo reset failed", e);
        } finally {
            // the clinics and helplines were deleted and added again: forget the lists kept in memory
            directory.forgetClinics();
            directory.forgetHelplines();
            ready = true;
        }
    }

    // "N hours ago"
    private LocalDateTime ago(double hours) {
        return now.minusMinutes(Math.round(hours * 60));
    }

    // ---------------------------------------------------------------- clinics (15)

    private void addClinics() {
        clinic(1, "Thane Animal Care Clinic", ClinicType.PRIVATE, "Naupada", "Gokhale Road, Naupada", "Thane", 19.1950, 72.9700, true);
        clinic(2, "Thane Govt Vet Dispensary", ClinicType.GOVT, "Wagle Estate", "Road No. 16, Wagle Estate", "Thane", 19.2040, 72.9580, false);
        clinic(3, "Ghodbunder Paws Shelter", ClinicType.NGO, "Ghodbunder Road", "Near Kasarvadavali, Ghodbunder Road", "Thane", 19.2500, 72.9700, true);
        clinic(4, "Bhandup Pet Hospital", ClinicType.PRIVATE, "Bhandup West", "LBS Marg, Bhandup West", "Mumbai", 19.1460, 72.9350, false);
        clinic(5, "Ghatkopar Vet Clinic", ClinicType.PRIVATE, "Ghatkopar East", "Pant Nagar, Ghatkopar East", "Mumbai", 19.0800, 72.9100, true);
        clinic(6, "Parel Govt Animal Hospital", ClinicType.GOVT, "Parel", "Dr. Ambedkar Road, Parel", "Mumbai", 19.0000, 72.8410, true);
        clinic(7, "Borivali Animal Rescue Home", ClinicType.NGO, "Borivali West", "Near Chikuwadi, Borivali West", "Mumbai", 19.2300, 72.8500, false);
        clinic(8, "Kalyan Gaushala", ClinicType.GAUSHALA, "Kalyan West", "Near Durgadi Fort, Kalyan West", "Kalyan", 19.2400, 73.1250, false);
        clinic(9, "Dombivli Pet Care", ClinicType.PRIVATE, "Dombivli East", "Phadke Road, Dombivli East", "Dombivli", 19.2150, 73.0900, false);
        clinic(10, "Badlapur Vet Clinic", ClinicType.PRIVATE, "Badlapur West", "Station Road, Badlapur West", "Badlapur", 19.1550, 73.2550, false);
        clinic(11, "Vashi Animal Clinic", ClinicType.PRIVATE, "Sector 17", "Sector 17, Vashi", "Navi Mumbai", 19.0760, 73.0000, true);
        clinic(12, "Pune Govt Vet Hospital", ClinicType.GOVT, "Aundh", "Aundh Road, Aundh", "Pune", 18.5600, 73.8070, true);
        clinic(13, "Hinjewadi Pet Clinic", ClinicType.PRIVATE, "Hinjewadi", "Phase 1, Hinjewadi", "Pune", 18.5900, 73.7400, false);
        clinic(14, "Kothrud Animal Shelter", ClinicType.NGO, "Kothrud", "Paud Road, Kothrud", "Pune", 18.5050, 73.8100, false);
        clinic(15, "Nashik Panchavati Gaushala", ClinicType.GAUSHALA, "Panchavati", "Near Tapovan, Panchavati", "Nashik", 20.0050, 73.7950, false);
    }

    private void clinic(int n, String name, ClinicType type, String area, String address, String city,
                        double lat, double lng, boolean open24h) {
        Clinic c = new Clinic();
        c.setName(name);
        c.setType(type);
        c.setArea(area);
        c.setAddress(address);
        c.setCity(city);
        c.setPhone(String.format("90000001%02d", n));       // made-up number (9000000101 ...): demo = true, so no Call button
        c.setLatitude(lat);
        c.setLongitude(lng);
        c.setOpen24h(open24h);
        c.setDemo(true);
        clinics[n] = clinicRepository.save(c);
    }

    // ---------------------------------------------------------------- helplines (8)

    private void addHelplines() {
        // real public numbers
        helpline("Emergency (police, fire, ambulance)", HelplineKind.EMERGENCY, "All India", "112", false);
        helpline("Fire brigade", HelplineKind.FIRE, "All India", "101", false);
        // made-up numbers (shown as "Demo number")
        helpline("Thane animal helpline", HelplineKind.ANIMAL_HELPLINE, "Thane", "9000000201", true);
        helpline("Mumbai animal helpline", HelplineKind.ANIMAL_HELPLINE, "Mumbai", "9000000202", true);
        helpline("Pune animal helpline", HelplineKind.ANIMAL_HELPLINE, "Pune", "9000000203", true);
        helpline("Nashik animal helpline", HelplineKind.ANIMAL_HELPLINE, "Nashik", "9000000204", true);
        helpline("Maharashtra forest dept (wild animals)", HelplineKind.FOREST, "All India", "9000000205", true);
        helpline("Kalyan-Dombivli rescue group", HelplineKind.NGO, "Kalyan", "9000000206", true);
    }

    private void helpline(String name, HelplineKind kind, String city, String phone, boolean demo) {
        Helpline h = new Helpline();
        h.setName(name);
        h.setKind(kind);
        h.setCity(city);
        h.setPhone(phone);
        h.setDemo(demo);
        h.setSample(true);
        helplineRepository.save(h);
    }

    // ---------------------------------------------------------------- photos (10, saved once, reused)

    private void addPhotos() {
        String[] names = { "dog-1", "dog-2", "dog-3", "cat-1", "cat-2", "cow-1", "cow-2", "bird-1", "goat-1", "horse-1" };
        for (String name : names) {
            try (InputStream in = new ClassPathResource("demo-photos/" + name + ".jpg").getInputStream()) {
                photos.put(name, photoService.saveBytes(in.readAllBytes()));
            } catch (IOException e) {
                // a missing demo photo is not a reason to stop: that SOS just has no photo
                log.warn("Demo photo missing: {}", name);
            }
        }
    }

    // ---------------------------------------------------------------- users (10) and SOS (28)

    private User user(String name, String email, String password, Role role, String city,
                      double lat, double lng, String place, int n) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(password));
        u.setRole(role);
        u.setCity(city);
        u.setPhone(String.format("90000000%02d", n));       // private, never shown publicly
        u.setVerified(true);
        u.setActive(true);
        u.setDemoAccount(true);                            // no emails are sent to sample users
        u.setLatitude(lat);
        u.setLongitude(lng);
        u.setLocationName(place);
        u.setCreatedAt(ago(24 * 30 - n * 24));            // joined some days ago
        return userRepository.save(u);
    }

    private void addUsersAndCases() {
        User vineet = user("Vineet Girase", "vineet@gmail.com", "Vineet@123", Role.ADMIN, "Badlapur", 19.1551, 73.2650, "Badlapur East", 1);
        User amit = user("Amit Shah", "amit@gmail.com", "Amit@123", Role.USER, "Thane", 19.1860, 72.9750, "Thane station", 2);
        User priya = user("Priya Patil", "priya@gmail.com", "Priya@123", Role.USER, "Mumbai", 19.0860, 72.9081, "Ghatkopar East", 3);
        User rohit = user("Rohit Jadhav", "rohit@gmail.com", "Rohit@123", Role.USER, "Mumbai", 19.1440, 72.9370, "Bhandup West", 4);
        User sneha = user("Sneha Kulkarni", "sneha@gmail.com", "Sneha@123", Role.USER, "Mumbai", 19.2290, 72.8573, "Borivali West", 5);
        User karan = user("Karan Mehta", "karan@gmail.com", "Karan@123", Role.USER, "Pune", 18.5308, 73.8475, "Shivajinagar", 6);
        User pooja = user("Pooja Deshmukh", "pooja@gmail.com", "Pooja@123", Role.USER, "Nashik", 19.9990, 73.7807, "Nashik CBS", 7);
        User neha = user("Neha Joshi", "neha@gmail.com", "Neha@123", Role.USER, "Dombivli", 19.2183, 73.0868, "Dombivli East", 8);
        User suresh = user("Suresh Pawar", "suresh@gmail.com", "Suresh@123", Role.USER, "Kalyan", 19.2437, 73.1355, "Kalyan station", 9);
        User anjali = user("Anjali More", "anjali@gmail.com", "Anjali@123", Role.USER, "Pune", 18.5913, 73.7389, "Hinjewadi", 10);

        notify(amit, "Welcome to JeevSetu! Set your location to get SOS alerts near you.", "/profile", ago(24 * 28), true);

        // ----- OPEN (11) -----
        RescueCase c1 = sos(Animal.DOG, null, Problem.BLEEDING, Urgency.EMERGENCY, "Station Road, Thane East", "Near the auto stand", "Thane",
                19.1863, 72.9762, amit, "dog-1", 0.5, "Cut on the back leg, bleeding a lot. Lying near the auto stand.");
        line(c1, neha, "Still here, near the bus stop. It is breathing.", 0.2, null);

        RescueCase c2 = sos(Animal.COW, null, Problem.ACCIDENT, Urgency.EMERGENCY, "Teen Hath Naka, Thane West", "Below the flyover", "Thane",
                19.1925, 72.9612, priya, "cow-1", 1, "Hit by a tempo. Sitting in the middle lane, cars going around it.");

        RescueCase c3 = sos(Animal.CAT, null, Problem.TRAPPED, Urgency.HELP, "LBS Marg, Bhandup West", "Behind the bus depot", "Mumbai",
                19.1440, 72.9370, rohit, "cat-1", 2, "Kitten stuck inside a drain pipe, crying for an hour.");
        line(c3, sneha, "Still here, I can hear it inside the pipe.", 1.2, null);

        sos(Animal.BIRD, null, Problem.TRAPPED, Urgency.HELP, "Dadar flyover, Dadar West", "Near the flower market", "Mumbai",
                19.0178, 72.8478, sneha, "bird-1", 3, "Kite caught in manja thread on the railing. It cannot fly.");

        sos(Animal.OTHER, "Snake", Problem.TRAPPED, Urgency.EMERGENCY, "Karve Road, Kothrud", "Behind the society gate", "Pune",
                18.5074, 73.8077, karan, null, 1.5, "Snake caught in a plastic net in the garden. Please don't touch it.");

        sos(Animal.GOAT, null, Problem.CANT_WALK, Urgency.HELP, "Panchavati, Nashik", "Near Ramkund", "Nashik",
                20.0063, 73.7910, pooja, "goat-1", 5, "Front leg looks hurt. It cannot stand up.");

        sos(Animal.DOG, null, Problem.SKIN, Urgency.HELP, "Manpada Road, Dombivli East", "Opposite the vegetable market", "Dombivli",
                19.2183, 73.0868, neha, "dog-2", 20, "Bad skin, hair falling off, very thin.");

        sos(Animal.MONKEY, null, Problem.ACCIDENT, Urgency.EMERGENCY, "Old Mumbai-Pune Highway, Lonavala", "Near the chikki shops", "Lonavala",
                18.7546, 73.4062, suresh, null, 4, "Monkey hit by a car, lying by the road. Other monkeys are around it.");

        RescueCase c9 = sos(Animal.DOG, null, Problem.WEAK, Urgency.HELP, "SV Road, Andheri West", "Outside the station exit", "Mumbai",
                19.1197, 72.8464, anjali, "dog-3", 6, "Very weak and hungry, not eating anything.");
        line(c9, priya, "Still here near the station gate. I gave it some water.", 4, null);
        flag(c9, rohit, "I passed here, there is no dog.", 3);
        flag(c9, sneha, "Looks like an old photo.", 2.5);
        flag(c9, neha, null, 2);

        RescueCase c10 = sos(Animal.CAT, null, Problem.SICK, Urgency.HELP, "Sector 9, Vashi", "Near the bus stop", "Navi Mumbai",
                19.0771, 72.9988, rohit, "cat-2", 30, "Cat vomiting and very quiet.");
        c10.setRemoved(true);
        c10.setRemovedReason("Same SOS posted twice");
        caseRepository.save(c10);
        notify(rohit, "Your " + c10.getTitle() + " SOS was removed by the admin: Same SOS posted twice", "/case/" + c10.getId(), ago(28), true);

        RescueCase c11 = sos(Animal.OTHER, "Buffalo", Problem.SICK, Urgency.HELP, "Old Panvel", "Near the lake", "Panvel",
                18.9894, 73.1175, karan, null, 8, "Buffalo lying down for a long time, not getting up.");
        flag(c11, amit, "Same buffalo was there last week, it is fine.", 6);

        // ----- GOING (5) -----
        RescueCase c12 = sos(Animal.DOG, null, Problem.ACCIDENT, Urgency.EMERGENCY, "Kalyan station, West", "Platform 1 side", "Kalyan",
                19.2437, 73.1355, priya, "dog-1", 1, "Hit by a bike, limping badly.");
        going(c12, amit, 1, false);
        line(c12, amit, "On my way, about 10 minutes away.", 0.6, null);
        notify(priya, "Amit is going to help your " + c12.getTitle() + " SOS.", "/case/" + c12.getId(), c12.getGoingAt(), false);

        RescueCase c13 = sos(Animal.COW, null, Problem.BLEEDING, Urgency.EMERGENCY, "Station Road, Badlapur East", "Next to the water tank", "Badlapur",
                19.1600, 73.2680, suresh, "cow-2", 2, "Deep cut on the leg from barbed wire.");
        going(c13, rohit, 2, true);
        line(c13, rohit, "Wound covered with a clean cloth, waiting for the auto.", 0.5, "cow-2");
        notify(suresh, "Rohit reached your " + c13.getTitle() + " SOS.", "/case/" + c13.getId(), c13.getReachedAt(), false);
        notify(vineet, "New SOS near you: " + c13.getTitle() + " (" + km(vineet, c13) + " km)", "/case/" + c13.getId(), c13.getCreatedAt(), false);

        RescueCase c14 = sos(Animal.CAT, null, Problem.CANT_WALK, Urgency.HELP, "Mulund West", "Near the post office", "Mumbai",
                19.1726, 72.9565, neha, "cat-1", 3, "Back legs not moving, dragging itself.");
        going(c14, sneha, 3, false);
        line(c14, sneha, "Taking an auto from Mulund station.", 1.8, null);

        RescueCase c15 = sos(Animal.HORSE, null, Problem.WEAK, Urgency.HELP, "Nashik Road", "Behind the bus stand", "Nashik",
                19.9473, 73.8418, pooja, "horse-1", 7, "Old horse left alone, very weak.");
        going(c15, karan, 7, true);
        line(c15, karan, "Gave it water and some grass. Calling the gaushala.", 2.5, "horse-1");

        RescueCase c16 = sos(Animal.BIRD, null, Problem.UNCONSCIOUS, Urgency.EMERGENCY, "Shivajinagar", "Under the metro pillar", "Pune",
                18.5308, 73.8475, karan, "bird-1", 1, "Pigeon fell down and is not moving.");
        going(c16, anjali, 1, false);
        line(c16, anjali, "Leaving now, 15 minutes away.", 0.7, null);

        // ----- AT_VET (4) -----
        RescueCase c17 = sos(Animal.DOG, null, Problem.BLEEDING, Urgency.EMERGENCY, "Ghatkopar East", "Near the railway bridge", "Mumbai",
                19.0860, 72.9081, amit, "dog-2", 10, "Bleeding from the mouth after a fight.");
        going(c17, priya, 10, true);
        line(c17, priya, "Wound covered with a clean cloth, waiting for the auto.", 6, "dog-2");
        atVet(c17, priya, 10, clinics[5], null);
        line(c17, priya, "The doctor is checking it now.", 2, null);
        notify(amit, "Priya took your " + c17.getTitle() + " SOS to " + clinics[5].getName() + ".", "/case/" + c17.getId(), c17.getAtVetAt(), false);

        RescueCase c18 = sos(Animal.GOAT, null, Problem.SICK, Urgency.HELP, "Ambernath East", "Near the Shiv temple", "Ambernath",
                19.2090, 73.1860, rohit, "goat-1", 14, "Goat not eating, stomach looks swollen.");
        going(c18, suresh, 14, true);
        atVet(c18, suresh, 14, null, "Ambernath gaushala");
        line(c18, suresh, "The gaushala people are looking after it.", 3, null);

        RescueCase c19 = sos(Animal.OTHER, "Donkey", Problem.CANT_WALK, Urgency.HELP, "Hinjewadi Phase 1", "Near the construction site", "Pune",
                18.5913, 73.7389, anjali, null, 22, "Donkey with a hurt leg, cannot walk.");
        going(c19, karan, 22, true);
        atVet(c19, karan, 22, clinics[13], null);
        line(c19, karan, "It is getting checked at the clinic.", 5, null);

        RescueCase c20 = sos(Animal.CAT, null, Problem.ACCIDENT, Urgency.EMERGENCY, "Borivali West", "Near the station footbridge", "Mumbai",
                19.2290, 72.8573, sneha, "cat-2", 9, "Hit by a scooter, front paw hurt.");
        going(c20, neha, 9, true);
        atVet(c20, neha, 9, clinics[7], null);
        line(c20, neha, "Clinic staff took it inside.", 1.5, "cat-2");

        // ----- SAFE (5) -----
        RescueCase c21 = sos(Animal.DOG, null, Problem.SKIN, Urgency.HELP, "Bandra West", "Near the bandstand", "Mumbai",
                19.0544, 72.8406, priya, "dog-3", 48, "Skin infection, scratching all the time.");
        going(c21, amit, 48, true);
        atVet(c21, amit, 48, clinics[6], null);
        line(c21, amit, "Skin cleaned at the clinic.", 12, null);
        safe(c21, amit, 48, "Skin treated at the clinic, back on its street.");

        RescueCase c22 = sos(Animal.COW, null, Problem.SICK, Urgency.HELP, "CBS, Nashik", "Near the bus stand gate", "Nashik",
                19.9990, 73.7807, pooja, "cow-1", 72, "Cow eating plastic, now not well.");
        going(c22, suresh, 72, true);
        atVet(c22, suresh, 72, clinics[15], null);
        line(c22, suresh, "The doctor checked it. It is eating again.", 20, null);
        safe(c22, suresh, 72, "Eating again, staying at the gaushala.");

        RescueCase c23 = sos(Animal.BIRD, null, Problem.TRAPPED, Urgency.HELP, "Kurla West", "Below the foot bridge", "Mumbai",
                19.0656, 72.8792, neha, "bird-1", 26, "Crow stuck in thread on a tree.");
        going(c23, rohit, 26, true);
        line(c23, rohit, "Thread removed. It is resting in a box.", 14, null);
        safe(c23, rohit, 26, "Cut the thread and let it rest in a box. It flew away in the evening.");

        RescueCase c24 = sos(Animal.MONKEY, null, Problem.BLEEDING, Urgency.EMERGENCY, "Pune station", "Near the parking gate", "Pune",
                18.5286, 73.8743, karan, null, 96, "Monkey with a cut on the arm.");
        going(c24, anjali, 96, true);
        atVet(c24, anjali, 96, clinics[12], null);
        line(c24, anjali, "The clinic cleaned the wound.", 30, null);
        safe(c24, anjali, 96, "Wound cleaned. It went back to its group.");

        RescueCase c25 = sos(Animal.OTHER, "Tortoise", Problem.WEAK, Urgency.HELP, "Upvan lake, Thane West", "Near the boat club", "Thane",
                19.2183, 72.9781, amit, null, 120, "Tortoise on the road, not moving much.");
        going(c25, sneha, 120, true);
        line(c25, sneha, "Moved it back near the water, away from people.", 60, null);
        safe(c25, sneha, 120, "Moved it back to the lake, away from the road.");
        notify(amit, "Sneha marked your " + c25.getTitle() + " SOS safe.", "/case/" + c25.getId(), c25.getSafeAt(), true);

        // ----- CLOSED (3) -----
        RescueCase c26 = sos(Animal.DOG, null, Problem.WEAK, Urgency.HELP, "CSMT, Fort", "Outside the subway", "Mumbai",
                18.9398, 72.8355, rohit, "dog-1", 50, "Old dog lying in the sun, very weak.");
        close(c26, rohit, 50, CloseReason.ANIMAL_GONE);

        RescueCase c27 = sos(Animal.OTHER, "Peacock", Problem.TRAPPED, Urgency.HELP, "Dombivli West", "Near the creek", "Dombivli",
                19.2235, 73.0790, suresh, null, 75, "Peacock stuck in a fence.");
        close(c27, suresh, 75, CloseReason.ALREADY_HELPED);

        RescueCase c28 = sos(Animal.CAT, null, Problem.WEAK, Urgency.HELP, "Ghodbunder Road, Thane West", "Near the petrol pump", "Thane",
                19.2585, 72.9681, sneha, "cat-1", 140, "Cat sitting under a car, looks weak.");
        close(c28, sneha, 140, CloseReason.WRONG_REPORT);

        // the new SOS near Amit, and the two fake reports for the admin
        notify(amit, "New SOS near you: " + c2.getTitle() + " (" + km(amit, c2) + " km)", "/case/" + c2.getId(), c2.getCreatedAt(), false);
        notify(vineet, "An SOS was reported as fake: " + c9.getTitle() + " (" + c9.getCode() + ").", "/case/" + c9.getId(), ago(2), false);
        notify(vineet, "An SOS was reported as fake: " + c11.getTitle() + " (" + c11.getCode() + ").", "/case/" + c11.getId(), ago(6), false);
    }

    // ---------------------------------------------------------------- small helpers

    // a new OPEN SOS, sent "hoursAgo" hours ago, with its "SOS sent" line
    private RescueCase sos(Animal animal, String other, Problem problem, Urgency urgency, String address, String landmark,
                           String city, double lat, double lng, User reporter, String photo, double hoursAgo, String note) {
        RescueCase c = new RescueCase();
        c.setAnimal(animal);
        c.setAnimalOther(other);
        c.setProblem(problem);
        c.setUrgency(urgency);
        c.setStatus(CaseStatus.OPEN);
        c.setAddress(address);
        c.setLandmark(landmark);
        c.setCity(city);
        c.setLatitude(lat);
        c.setLongitude(lng);
        c.setReporter(reporter);
        c.setPhotoId(photo == null ? null : photos.get(photo));
        c.setNote(note);
        c.setDemo(true);
        c.setCreatedAt(ago(hoursAgo));
        c.setUpdatedAt(ago(hoursAgo));
        caseRepository.save(c);
        status(c, reporter, "SOS sent", c.getCreatedAt());
        return c;
    }

    // someone pressed "I'm going" (at 20% of the case age) and maybe reached (at 40%)
    private void going(RescueCase c, User helper, double age, boolean reached) {
        c.setHelper(helper);
        c.setStatus(CaseStatus.GOING);
        c.setGoingAt(ago(age * 0.8));
        c.setUpdatedAt(c.getGoingAt());
        status(c, helper, helper.getFirstName() + " is going to help", c.getGoingAt());
        if (reached) {
            c.setReached(true);
            c.setReachedAt(ago(age * 0.6));
            c.setUpdatedAt(c.getReachedAt());
            status(c, helper, helper.getFirstName() + " reached the spot", c.getReachedAt());
        }
        caseRepository.save(c);
    }

    // taken to a clinic from the list, or to a typed place (at 50% of the case age)
    private void atVet(RescueCase c, User helper, double age, Clinic clinic, String clinicOther) {
        c.setStatus(CaseStatus.AT_VET);
        c.setClinic(clinic);
        c.setClinicOther(clinicOther);
        c.setAtVetAt(ago(age * 0.5));
        c.setUpdatedAt(c.getAtVetAt());
        status(c, helper, "Taken to " + (clinic != null ? clinic.getName() : clinicOther), c.getAtVetAt());
        caseRepository.save(c);
    }

    // marked safe (at 15% of the case age)
    private void safe(RescueCase c, User helper, double age, String note) {
        c.setStatus(CaseStatus.SAFE);
        c.setSafeNote(note);
        c.setSafeAt(ago(age * 0.15));
        c.setUpdatedAt(c.getSafeAt());
        status(c, helper, "Marked safe by " + helper.getFirstName(), c.getSafeAt());
        caseRepository.save(c);
    }

    private void close(RescueCase c, User reporter, double age, CloseReason reason) {
        c.setStatus(CaseStatus.CLOSED);
        c.setCloseReason(reason);
        c.setClosedAt(ago(age * 0.7));
        c.setUpdatedAt(c.getClosedAt());
        status(c, reporter, "SOS closed: " + reason.getLabel(), c.getClosedAt());
        caseRepository.save(c);
    }

    private void status(RescueCase c, User user, String text, LocalDateTime time) {
        CaseUpdate u = new CaseUpdate(c, user, text, UpdateType.STATUS);
        u.setDemo(true);
        u.setCreatedAt(time);
        updateRepository.save(u);
    }

    // a person's update in the timeline, "hoursAgo" hours ago, maybe with a photo
    private void line(RescueCase c, User user, String text, double hoursAgo, String photo) {
        CaseUpdate u = new CaseUpdate(c, user, text, UpdateType.UPDATE);
        u.setDemo(true);
        u.setCreatedAt(ago(hoursAgo));
        u.setPhotoId(photo == null ? null : photos.get(photo));
        updateRepository.save(u);
        if (u.getCreatedAt().isAfter(c.getUpdatedAt())) {
            c.setUpdatedAt(u.getCreatedAt());
            caseRepository.save(c);
        }
    }

    private void flag(RescueCase c, User user, String reason, double hoursAgo) {
        CaseFlag f = new CaseFlag(c, user, reason);
        f.setCreatedAt(ago(hoursAgo));
        flagRepository.save(f);
        c.setFlagCount(c.getFlagCount() + 1);
        caseRepository.save(c);
    }

    private void notify(User user, String message, String link, LocalDateTime time, boolean seen) {
        Notification n = new Notification(user, message, link);
        n.setCreatedAt(time);
        n.setSeen(seen);
        notificationRepository.save(n);
    }

    // distance from a user's saved place to an SOS, 1 decimal
    private double km(User u, RescueCase c) {
        return GeoUtil.round1(GeoUtil.distanceKm(u.getLatitude(), u.getLongitude(), c.getLatitude(), c.getLongitude()));
    }
}
