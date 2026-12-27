package com.jeevsetu.services;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Stops password guessing: 5 wrong passwords for one email FROM ONE ADDRESS -> that address waits 10 minutes.
// The count is per email + address (kept in memory), not on the account itself. So a stranger who types
// wrong passwords for your email only locks himself out: you can still log in from your own phone.
@Component
public class LoginGuard {

    static final int MAX_WRONG = 5;
    static final long WAIT_MILLIS = 10 * 60_000;
    private static final int MAX_ENTRIES = 50_000;      // memory can't grow forever

    // wrong tries of one email + address, and when the first of them happened
    private static class Tries {
        int wrong;
        long firstAt = System.currentTimeMillis();
    }

    private final Map<String, Tries> tries = new ConcurrentHashMap<>();

    private static String key(String email, String ip) {
        return email + " " + ip;
    }

    private static boolean isOld(Tries t) {
        return System.currentTimeMillis() - t.firstAt >= WAIT_MILLIS;
    }

    // true = too many wrong passwords from this address in the last 10 minutes
    public boolean isLocked(String email, String ip) {
        Tries t = tries.get(key(email, ip));
        return t != null && !isOld(t) && t.wrong >= MAX_WRONG;
    }

    // counts one wrong password; returns true when this one reached the limit.
    // compute() runs for one key at a time, so two requests at the same moment can't both be "the 4th".
    public boolean wrongPassword(String email, String ip) {
        if (tries.size() >= MAX_ENTRIES) {
            cleanUp();
        }
        Tries now = tries.compute(key(email, ip), (k, old) -> {
            Tries t = (old == null || isOld(old)) ? new Tries() : old;
            t.wrong++;
            return t;
        });
        return now.wrong >= MAX_WRONG;
    }

    // the right password: start counting again from 0
    public void rightPassword(String email, String ip) {
        tries.remove(key(email, ip));
    }

    // every 5 minutes: forget tries older than 10 minutes
    @Scheduled(fixedDelay = 5 * 60_000)
    public void cleanUp() {
        tries.values().removeIf(LoginGuard::isOld);
    }
}
