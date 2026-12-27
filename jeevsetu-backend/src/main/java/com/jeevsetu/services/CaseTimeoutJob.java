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
// 1) A helper pressed "I'm going" and then went quiet: the SOS is open again, so another person can help
//    (the animal should not wait for someone who is not coming). "Quiet" = the SOS's releaseAt time has passed:
//      - not reached within 60 minutes (each update from the helper gives 60 more, at most 2 hours in total)
//      - reached, but no safe / at-vet / update for 3 hours (at most 6 hours in total)
// 2) An SOS that is still open with no change for 7 days is closed (reason EXPIRED).
// 3) Notifications older than 60 days are deleted.
// The sample SOS (demo = true) are skipped, so the demo always looks alive.
@Component
public class CaseTimeoutJob {

    static final int OPEN_DAYS = 7;
    static final int KEEP_NOTIFICATIONS_DAYS = 60;

    @Autowired
    private RescueCaseRepository caseRepository;

    @Autowired
    private CaseUpdateRepository updateRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CaseService caseService;

    // first run 1 minute after start, then 5 minutes after each run ends
    @Scheduled(initialDelay = 60_000, fixedDelay = 5 * 60_000)
    @Transactional
    public void run() {
        runAt(LocalDateTime.now().withNano(0));
    }

    // the work itself, with "now" passed in so a test can choose the time. Returns how many SOS changed.
    @Transactional
    public int runAt(LocalDateTime now) {
        int changed = 0;

        for (RescueCase c : caseRepository.findHelpersToRelease(now, now.minusMinutes(CaseService.REACH_MINUTES))) {
            User helper = c.getHelper();
            boolean reached = c.isReached();
            String why = reached ? "no news from the helper for a long time" : "the helper didn't reach in time";
            caseService.reopen(c, helper, "Released automatically: " + why);
            String link = "/case/" + c.getId();
            notificationService.notify(c.getReporter(), "Your " + c.getTitle() + " SOS is open again: " + why + ".", link);
            notificationService.notify(helper, reached
                    ? "We heard nothing more about the " + c.getTitle() + " SOS, so it is open again for others."
                    : "You didn't reach the " + c.getTitle() + " SOS in time, so it is open again for others.", link);
            // people nearby are told it needs a helper again (each automatic release, at most one per hour per SOS)
            caseService.alertNearby(c, CaseService.NEEDS_HELPER_AGAIN, helper);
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
        // 3) housekeeping: notifications older than 60 days are deleted, so the table does not grow forever
        notificationService.deleteOlderThan(now.minusDays(KEEP_NOTIFICATIONS_DAYS));
        return changed;
    }
}
