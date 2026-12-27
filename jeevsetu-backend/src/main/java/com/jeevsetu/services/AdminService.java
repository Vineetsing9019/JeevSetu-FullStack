package com.jeevsetu.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.dto.Dtos.AdminUserDto;
import com.jeevsetu.dto.Dtos.CaseDto;
import com.jeevsetu.dto.Dtos.FlagDto;
import com.jeevsetu.dto.Dtos.UserDto;
import com.jeevsetu.dto.Forms.RemoveForm;
import com.jeevsetu.models.CaseFlag;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseFlagRepository;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;

// Admin screens: numbers, "reported as fake" list, keep / remove / restore, users
@Service
public class AdminService {

    @Autowired
    private RescueCaseRepository caseRepository;

    @Autowired
    private CaseFlagRepository flagRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CaseService caseService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CaseMapper mapper;

    @Autowired
    private PhotoService photoService;

    // true only on the public online demo, where anybody can press "Try as Admin"
    @Value("${app.demo.show-code:false}")
    private boolean publicDemo;

    public static final String DEMO_PROTECTED =
            "Not allowed on the public demo, so the next visitor sees the same data.";

    // on the public demo a real person's phone, email and address are partly hidden (sample accounts are not)
    private boolean hideDetails(User u) {
        return publicDemo && !u.isDemoAccount();
    }

    // On the public demo anybody can press "Try as Admin". The sample SOS can't be kept or removed there,
    // so the next visitor sees the same data. An SOS a visitor sent can still be removed (to try the feature).
    private void stopIfSample(RescueCase c) {
        if (publicDemo && c.isDemo()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, DEMO_PROTECTED);
        }
    }

    // the admin's numbers: counted by the database (one GROUP BY for the statuses), so no SOS rows are loaded
    public Map<String, Long> stats() {
        Map<CaseStatus, Long> perStatus = CaseService.perStatus(caseRepository.countByStatus(-1L));
        Map<String, Long> body = new LinkedHashMap<>();
        body.put("needHelp", perStatus.get(CaseStatus.OPEN));
        body.put("beingHelped", perStatus.get(CaseStatus.GOING) + perStatus.get(CaseStatus.AT_VET));
        body.put("safe", perStatus.get(CaseStatus.SAFE));
        body.put("closed", perStatus.get(CaseStatus.CLOSED));
        body.put("removed", caseRepository.countByRemovedTrue());
        body.put("flagged", caseRepository.countByRemovedFalseAndFlagCountGreaterThanAndReviewedFalse(0));
        body.put("users", userRepository.count());
        body.put("blockedUsers", userRepository.countByActiveFalse());
        return body;
    }

    // all SOS (status default ALL), removed = "true" / "false" / null for both. Newest first, one page at a time.
    // The database filters, sorts and cuts the page (it used to load the whole table and filter in Java).
    @Transactional(readOnly = true)
    public List<CaseDto> cases(User admin, String status, String removed, Integer page, Integer size) {
        List<CaseStatus> wanted = CaseService.statusesFor(status == null ? "ALL" : status);
        if (removed != null && !removed.equals("true") && !removed.equals("false")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid option.");
        }
        List<Boolean> removedValues = removed == null ? List.of(true, false) : List.of(removed.equals("true"));
        return mapper.cases(caseRepository.findForAdmin(wanted, removedValues, CaseService.pageOf(page, size)), admin, null, null);
    }

    // most flags first, then the newest
    @Transactional(readOnly = true)
    public List<CaseDto> flagged(User admin, Integer page, Integer size) {
        Pageable p = CaseService.pageOf(page, size);
        Sort mostFlagsFirst = Sort.by(Sort.Direction.DESC, "flagCount").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        return mapper.cases(caseRepository.findByRemovedFalseAndReviewedFalseAndFlagCountGreaterThan(
                0, PageRequest.of(p.getPageNumber(), p.getPageSize(), mostFlagsFirst)), admin, null, null);
    }

    @Transactional(readOnly = true)
    public List<FlagDto> flags(Long caseId) {
        caseService.load(caseId);       // 404 if there is no such SOS
        List<FlagDto> result = new ArrayList<>();
        for (CaseFlag f : flagRepository.findByRescueCaseIdOrderByIdAsc(caseId)) {
            result.add(new FlagDto(mapper.person(f.getUser()), f.getReason(), f.getCreatedAt()));
        }
        return result;
    }

    // "Keep, it's real": the flags are deleted and nobody can flag it again
    @Transactional
    public CaseDto keep(Long id, User admin) {
        RescueCase c = caseService.load(id);
        stopIfSample(c);
        flagRepository.deleteAll(flagRepository.findByRescueCaseIdOrderByIdAsc(id));
        c.setFlagCount(0);
        c.setReviewed(true);
        return mapper.caseDto(c, admin, null, null);
    }

    // soft hide: nothing is deleted, the reporter is told why.
    // reviewed = true: the admin has judged this SOS, so it never goes back to the "Reported as fake" list
    // (not even after Restore) and nobody can report it as fake again. The old flags stay as history.
    @Transactional
    public CaseDto remove(Long id, User admin, RemoveForm form) {
        RescueCase c = caseService.load(id);
        if (c.isRemoved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This SOS is already removed.");
        }
        stopIfSample(c);
        c.setRemoved(true);
        c.setRemovedReason(form.reason());
        photoService.setHidden(c, true);        // its photos are now only for the reporter and the admin
        c.setReviewed(true);
        String link = "/case/" + c.getId();
        notificationService.notify(c.getReporter(),
                "Your " + c.getTitle() + " SOS was removed by the admin: " + form.reason(), link);
        // the helper on the way must know too (the SOS disappears from their list) ...
        notificationService.notify(c.getHelper(),
                "The " + c.getTitle() + " SOS you were helping was removed by the admin: " + form.reason(), "/mine");
        // ... and so must the people who reported it as fake
        for (CaseFlag f : flagRepository.findByRescueCaseIdOrderByIdAsc(id)) {
            notificationService.notify(f.getUser(),
                    "Thanks for your report: the " + c.getTitle() + " SOS (" + c.getCode() + ") was removed by the admin.", "/nearby");
        }
        return mapper.caseDto(c, admin, null, null);
    }

    @Transactional
    public CaseDto restore(Long id, User admin) {
        RescueCase c = caseService.load(id);
        if (!c.isRemoved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This SOS is not removed.");
        }
        c.setRemoved(false);
        // removedReason is kept: it is the history of why the SOS was hidden once (removed = false says it is live)
        photoService.setHidden(c, false);
        c.setReviewed(true);        // checked by the admin: not back in the fake list
        notificationService.notify(c.getReporter(), "Your " + c.getTitle() + " SOS is visible again.", "/case/" + c.getId());
        notificationService.notify(c.getHelper(), "The " + c.getTitle() + " SOS you were helping is visible again.", "/case/" + c.getId());
        return mapper.caseDto(c, admin, null, null);
    }

    // turns rows of [userId, count] from a GROUP BY query into a map: userId -> count
    private Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }

    // users list with search (name, email or phone contains q), one page at a time, searched by the database.
    // The "reported" and "helped" numbers come from 2 GROUP BY queries for the users on this page only.
    // On the public demo, real people's details are partly hidden (DemoPrivacy): they are found by name,
    // or by their whole phone number (a part of a number does not match, or it could be guessed digit by digit).
    @Transactional(readOnly = true)
    public List<AdminUserDto> users(String q, Integer page, Integer size) {
        String typed = q == null ? "" : q.trim().toLowerCase();
        List<User> users = userRepository.searchForAdmin("%" + typed + "%", typed, !publicDemo, CaseService.pageOf(page, size));
        List<Long> ids = new ArrayList<>();
        for (User u : users) {
            ids.add(u.getId());
        }
        Map<Long, Long> reportsByUser = toMap(caseRepository.countReportsPerUser(ids));
        Map<Long, Long> helpsByUser = toMap(caseRepository.countHelpsPerUser(ids));
        List<AdminUserDto> result = new ArrayList<>();
        for (User u : users) {
            int reports = reportsByUser.getOrDefault(u.getId(), 0L).intValue();
            int helped = helpsByUser.getOrDefault(u.getId(), 0L).intValue();
            AdminUserDto dto = new AdminUserDto(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getCity(), u.getAddress(),
                    u.getRole().name(), u.getLatitude(), u.getLongitude(), u.getLocationName(),
                    u.isActive(), u.getCreatedAt(), reports, helped, u.isVerified());
            result.add(hideDetails(u) ? DemoPrivacy.mask(dto) : dto);
        }
        return result;
    }

    // block / unblock (a blocked user's token stops working at once)
    @Transactional
    public UserDto toggleActive(Long id, User admin) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (u.getId().equals(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You can't block yourself.");
        }
        // on the public demo the sample accounts (Try as User ...) can't be blocked
        if (publicDemo && u.isDemoAccount()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, DEMO_PROTECTED);
        }
        u.setActive(!u.isActive());
        if (!u.isActive()) {
            // a blocked person can't come: every SOS they were going to is open again for other helpers
            for (RescueCase c : caseRepository.findByHelperIdAndStatusAndRemovedFalse(u.getId(), CaseStatus.GOING)) {
                caseService.reopen(c, admin, "The helper can't come anymore. The SOS is open again");
                notificationService.notify(c.getReporter(),
                        "Your " + c.getTitle() + " SOS is open again: the helper can't come anymore.", "/case/" + c.getId());
                caseService.alertNearby(c, CaseService.NEEDS_HELPER_AGAIN, u);
            }
        }
        UserDto dto = mapper.user(userRepository.save(u));
        return hideDetails(u) ? DemoPrivacy.mask(dto) : dto;
    }
}
