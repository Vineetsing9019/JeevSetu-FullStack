package com.jeevsetu.services;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.CloseReason;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.UpdateType;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.RescueCaseRepository;

// Runs by itself every 5 minutes (@Scheduled, turned on by @EnableScheduling in JeevSetuApplication).
// 1) A helper pressed "I'm going" but did not reach in 60 minutes: the SOS is open again,
//    so another person can help (the animal should not wait for someone who is not coming).
// 2) An SOS that is still open with no change for 7 days is closed (reason EXPIRED).
// The sample SOS (demo = true) are skipped, so the demo always looks alive.
@Component
public class CaseTimeoutJob {

    static final int GOING_MINUTES = 60;
    static final int OPEN_DAYS = 7;

    @Autowired
    private RescueCaseRepository caseRepository;

    @Autowired
    private CaseUpdateRepository updateRepository;

    @Autowired
    private NotificationService notificationService;

    // first run 1 minute after start, then 5 minutes after each run ends
    @Scheduled(initialDelay = 60_000, fixedDelay = 5 * 60_000)
    @Transactional
    public void run() {
        runAt(LocalDateTime.now().withNano(0));
    }

    // the work itself, with "now" passed in so a test can choose the time. Returns how many SOS changed.
    public int runAt(LocalDateTime now) {
        int changed = 0;

        for (RescueCase c : caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndReachedFalseAndGoingAtBefore(
                CaseStatus.GOING, now.minusMinutes(GOING_MINUTES))) {
            User helper = c.getHelper();
            c.setHelper(null);
            c.setReached(false);
            c.setGoingAt(null);
            c.setReachedAt(null);
            c.setStatus(CaseStatus.OPEN);
            c.setUpdatedAt(now);
            updateRepository.save(new CaseUpdate(c, helper,
                    "Released automatically: the helper didn't reach in 60 minutes", UpdateType.STATUS));
            String link = "/case/" + c.getId();
            notificationService.notify(c.getReporter(),
                    "Your " + c.getTitle() + " SOS is open again: the helper didn't reach in 60 minutes.", link);
            notificationService.notify(helper,
                    "You didn't reach the " + c.getTitle() + " SOS in 60 minutes, so it is open again for others.", link);
            changed++;
        }

        for (RescueCase c : caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndUpdatedAtBefore(
                CaseStatus.OPEN, now.minusDays(OPEN_DAYS))) {
            c.setStatus(CaseStatus.CLOSED);
            c.setCloseReason(CloseReason.EXPIRED);
            c.setClosedAt(now);
            c.setUpdatedAt(now);
            updateRepository.save(new CaseUpdate(c, c.getReporter(),
                    "SOS closed: " + CloseReason.EXPIRED.getLabel(), UpdateType.STATUS));
            notificationService.notify(c.getReporter(),
                    "Your " + c.getTitle() + " SOS had no update for 7 days, so it was closed.", "/case/" + c.getId());
            changed++;
        }
        return changed;
    }
}
