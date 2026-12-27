package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Wrong passwords are counted per email + address, so a stranger can't lock the real owner out
class LoginGuardTest {

    private final LoginGuard guard = new LoginGuard();

    @Test
    @DisplayName("5 wrong passwords from one address lock that address only; the owner on another address is free")
    void strangerLocksOnlyHimself() {
        for (int i = 0; i < 4; i++) {
            assertThat(guard.wrongPassword("meera@example.com", "203.0.113.9")).isFalse();
        }
        assertThat(guard.wrongPassword("meera@example.com", "203.0.113.9")).isTrue();     // the 5th

        assertThat(guard.isLocked("meera@example.com", "203.0.113.9")).isTrue();
        assertThat(guard.isLocked("meera@example.com", "198.51.100.7")).isFalse();        // her own phone
        assertThat(guard.isLocked("amit@example.com", "203.0.113.9")).isFalse();          // another account
    }

    @Test
    @DisplayName("the right password starts the count again from 0")
    void rightPasswordResets() {
        for (int i = 0; i < 4; i++) {
            guard.wrongPassword("meera@example.com", "203.0.113.9");
        }
        guard.rightPassword("meera@example.com", "203.0.113.9");

        assertThat(guard.wrongPassword("meera@example.com", "203.0.113.9")).isFalse();
        assertThat(guard.isLocked("meera@example.com", "203.0.113.9")).isFalse();
    }
}
