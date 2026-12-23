package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.jeevsetu.models.Animal;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.CloseReason;
import com.jeevsetu.models.Problem;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.RescueCaseRepository;

// The @Scheduled job: a helper who didn't reach in 60 minutes is released, an SOS open for 7 days is closed
@ExtendWith(MockitoExtension.class)
class CaseTimeoutJobTest {

    @Mock private RescueCaseRepository caseRepository;
    @Mock private CaseUpdateRepository updateRepository;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private CaseTimeoutJob job;

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 23, 12, 0);
    private User reporter;
    private User helper;

    private static User user(Long id, String name) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        return u;
    }

    private RescueCase sos(CaseStatus status) {
        RescueCase c = new RescueCase();
        c.setId(7L);
        c.setAnimal(Animal.DOG);
        c.setProblem(Problem.BLEEDING);
        c.setReporter(reporter);
        c.setStatus(status);
        return c;
    }

    @BeforeEach
    void setUp() {
        reporter = user(1L, "Priya Patil");
        helper = user(2L, "Amit Shah");
    }

    @Test
    @DisplayName("GOING for more than 60 minutes without reaching -> OPEN again, helper cleared, both told")
    void releasesLateHelper() {
        RescueCase c = sos(CaseStatus.GOING);
        c.setHelper(helper);
        c.setGoingAt(now.minusMinutes(75));
        when(caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndReachedFalseAndGoingAtBefore(
                CaseStatus.GOING, now.minusMinutes(60))).thenReturn(List.of(c));
        when(caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndUpdatedAtBefore(eq(CaseStatus.OPEN), any()))
                .thenReturn(List.of());

        assertThat(job.runAt(now)).isEqualTo(1);

        assertThat(c.getStatus()).isEqualTo(CaseStatus.OPEN);
        assertThat(c.getHelper()).isNull();
        assertThat(c.getGoingAt()).isNull();
        ArgumentCaptor<CaseUpdate> line = ArgumentCaptor.forClass(CaseUpdate.class);
        verify(updateRepository).save(line.capture());
        assertThat(line.getValue().getText()).isEqualTo("Released automatically: the helper didn't reach in 60 minutes");
        verify(notificationService).notify(eq(reporter), anyString(), eq("/case/7"));
        verify(notificationService).notify(eq(helper), anyString(), eq("/case/7"));
    }

    @Test
    @DisplayName("an SOS open with no change for 7 days is closed with reason EXPIRED")
    void closesOldOpenSos() {
        RescueCase c = sos(CaseStatus.OPEN);
        c.setUpdatedAt(now.minusDays(8));
        when(caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndReachedFalseAndGoingAtBefore(eq(CaseStatus.GOING), any()))
                .thenReturn(List.of());
        when(caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndUpdatedAtBefore(CaseStatus.OPEN, now.minusDays(7)))
                .thenReturn(List.of(c));

        assertThat(job.runAt(now)).isEqualTo(1);

        assertThat(c.getStatus()).isEqualTo(CaseStatus.CLOSED);
        assertThat(c.getCloseReason()).isEqualTo(CloseReason.EXPIRED);
        assertThat(c.getClosedAt()).isEqualTo(now);
        verify(notificationService).notify(eq(reporter), anyString(), eq("/case/7"));
    }

    @Test
    @DisplayName("nothing too old: nothing changes and nobody is told")
    void nothingToDo() {
        when(caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndReachedFalseAndGoingAtBefore(eq(CaseStatus.GOING), any()))
                .thenReturn(List.of());
        when(caseRepository.findByRemovedFalseAndDemoFalseAndStatusAndUpdatedAtBefore(eq(CaseStatus.OPEN), any()))
                .thenReturn(List.of());

        assertThat(job.runAt(now)).isZero();
        verify(updateRepository, never()).save(any());
        verify(notificationService, never()).notify(any(), anyString(), anyString());
    }
}
