package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.dto.Forms.CloseForm;
import com.jeevsetu.models.Animal;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.CloseReason;
import com.jeevsetu.models.Problem;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.Role;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseFlagRepository;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.ClinicRepository;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;

// The SOS status steps: OPEN -> GOING -> (reached) -> AT_VET / SAFE, or OPEN -> CLOSED.
// Each step checks: removed? -> right status? -> right person?
@ExtendWith(MockitoExtension.class)
class CaseServiceTest {

    @Mock private RescueCaseRepository caseRepository;
    @Mock private CaseUpdateRepository updateRepository;
    @Mock private CaseFlagRepository flagRepository;
    @Mock private ClinicRepository clinicRepository;
    @Mock private UserRepository userRepository;
    @Mock private PhotoService photoService;
    @Mock private NotificationService notificationService;
    @Mock private CaseMapper mapper;

    @InjectMocks
    private CaseService caseService;

    private User reporter;
    private User helper;
    private User stranger;
    private User admin;
    private RescueCase sos;

    @BeforeEach
    void setUp() {
        reporter = user(1L, "Amit Shah", Role.USER);
        helper = user(2L, "Priya Patil", Role.USER);
        stranger = user(3L, "Rohit Jadhav", Role.USER);
        admin = user(9L, "Vineet Girase", Role.ADMIN);

        sos = new RescueCase();
        sos.setId(42L);
        sos.setAnimal(Animal.DOG);
        sos.setProblem(Problem.BLEEDING);
        sos.setReporter(reporter);
        sos.setLatitude(19.2);
        sos.setLongitude(72.97);
        sos.setStatus(CaseStatus.OPEN);
    }

    private static User user(Long id, String name, Role role) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setRole(role);
        return u;
    }

    private void sosInDatabase() {
        when(caseRepository.findWithPeopleById(42L)).thenReturn(Optional.of(sos));
    }

    private static HttpStatus statusOf(Throwable e) {
        return HttpStatus.valueOf(((ResponseStatusException) e).getStatusCode().value());
    }

    @Nested
    @DisplayName("I'm going to help")
    class Help {

        @Test
        @DisplayName("an OPEN SOS becomes GOING with me as the helper, and the reporter is told")
        void openBecomesGoing() {
            sosInDatabase();

            caseService.help(42L, helper);

            assertThat(sos.getStatus()).isEqualTo(CaseStatus.GOING);
            assertThat(sos.getHelper()).isSameAs(helper);
            assertThat(sos.isReached()).isFalse();
            assertThat(sos.getGoingAt()).isNotNull();
            verify(updateRepository).save(any(CaseUpdate.class));
            verify(notificationService).notify(eq(reporter), anyString(), eq("/case/42"));
        }

        @Test
        @DisplayName("a person already going to 2 SOS can't take a third (409)")
        void atMostTwoAtOnce() {
            sosInDatabase();
            when(caseRepository.countByHelperIdAndStatusAndReachedFalseAndRemovedFalse(2L, CaseStatus.GOING)).thenReturn(2L);

            assertThatThrownBy(() -> caseService.help(42L, helper))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.CONFLICT))
                    .hasMessageContaining("already going to 2 SOS");
            assertThat(sos.getStatus()).isEqualTo(CaseStatus.OPEN);
        }

        @Test
        @DisplayName("I'm going sets the automatic release 60 minutes ahead")
        void releaseTimeIsSet() {
            sosInDatabase();

            caseService.help(42L, helper);

            assertThat(sos.getReleaseAt()).isEqualTo(sos.getGoingAt().plusMinutes(60));
        }

        @Test
        @DisplayName("the reporter can't help on their own SOS (403)")
        void reporterCannotHelp() {
            sosInDatabase();

            assertThatThrownBy(() -> caseService.help(42L, reporter))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
            assertThat(sos.getStatus()).isEqualTo(CaseStatus.OPEN);
            verify(notificationService, never()).notify(any(), anyString(), anyString());
        }

        @Test
        @DisplayName("a second helper gets 409 when someone is already going")
        void secondHelperGetsConflict() {
            sos.setStatus(CaseStatus.GOING);
            sos.setHelper(helper);
            sosInDatabase();

            assertThatThrownBy(() -> caseService.help(42L, stranger))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.CONFLICT))
                    .hasMessageContaining("Priya is already going to help. Thank you!");
            assertThat(sos.getHelper()).isSameAs(helper);
        }

        @Test
        @DisplayName("an SOS removed by the admin can't be helped (409)")
        void removedSos() {
            sos.setRemoved(true);
            sosInDatabase();

            assertThatThrownBy(() -> caseService.help(42L, helper))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.CONFLICT))
                    .hasMessageContaining("removed by the admin");
        }

        @Test
        @DisplayName("an unknown SOS id gives 404")
        void unknownSos() {
            when(caseRepository.findWithPeopleById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> caseService.help(99L, helper))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("reached and release")
    class ReachedAndRelease {

        @BeforeEach
        void going() {
            sos.setStatus(CaseStatus.GOING);
            sos.setHelper(helper);
            sosInDatabase();
        }

        @Test
        @DisplayName("the helper marks reached, only once")
        void reachedOnce() {
            caseService.reached(42L, helper);
            assertThat(sos.isReached()).isTrue();
            assertThat(sos.getReachedAt()).isNotNull();

            assertThatThrownBy(() -> caseService.reached(42L, helper))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.CONFLICT));
        }

        @Test
        @DisplayName("only the helper can mark reached (403)")
        void onlyHelperReaches() {
            assertThatThrownBy(() -> caseService.reached(42L, stranger))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
            assertThat(sos.isReached()).isFalse();
        }

        @Test
        @DisplayName("release opens the SOS again and clears the helper")
        void releaseOpensAgain() {
            sos.setReached(true);

            caseService.release(42L, helper);

            assertThat(sos.getStatus()).isEqualTo(CaseStatus.OPEN);
            assertThat(sos.getHelper()).isNull();
            assertThat(sos.isReached()).isFalse();
            assertThat(sos.getGoingAt()).isNull();
            assertThat(sos.getReachedAt()).isNull();
            assertThat(sos.getReleaseAt()).isNull();
        }

        @Test
        @DisplayName("the reporter can free the SOS when the helper did not come, even after 'reached'; the helper is told")
        void reporterCanRelease() {
            sos.setReached(true);

            caseService.release(42L, reporter);

            assertThat(sos.getStatus()).isEqualTo(CaseStatus.OPEN);
            assertThat(sos.getHelper()).isNull();
            verify(notificationService).notify(eq(helper), anyString(), eq("/case/42"));
        }

        @Test
        @DisplayName("the admin can free it too; a stranger can't (403)")
        void adminCanReleaseStrangerCannot() {
            assertThatThrownBy(() -> caseService.release(42L, stranger))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
            assertThat(sos.getStatus()).isEqualTo(CaseStatus.GOING);

            caseService.release(42L, admin);
            assertThat(sos.getStatus()).isEqualTo(CaseStatus.OPEN);
        }

        @Test
        @DisplayName("reaching moves the automatic release 3 hours ahead")
        void reachedMovesRelease() {
            sos.setGoingAt(java.time.LocalDateTime.now().minusMinutes(20));

            caseService.reached(42L, helper);

            assertThat(sos.getReleaseAt()).isEqualTo(sos.getReachedAt().plusHours(3));
        }
    }

    @Nested
    @DisplayName("close")
    class Close {

        private final CloseForm form = new CloseForm("ANIMAL_GONE");

        @Test
        @DisplayName("the reporter closes an OPEN SOS with a reason")
        void reporterCloses() {
            sosInDatabase();

            caseService.close(42L, reporter, form);

            assertThat(sos.getStatus()).isEqualTo(CaseStatus.CLOSED);
            assertThat(sos.getCloseReason()).isEqualTo(CloseReason.ANIMAL_GONE);
            assertThat(sos.getClosedAt()).isNotNull();
            verify(notificationService, never()).notify(any(), anyString(), anyString());   // no need to tell yourself
        }

        @Test
        @DisplayName("the admin can close it too, and the reporter is told")
        void adminCloses() {
            sosInDatabase();

            caseService.close(42L, admin, form);

            assertThat(sos.getStatus()).isEqualTo(CaseStatus.CLOSED);
            verify(notificationService).notify(eq(reporter), anyString(), eq("/case/42"));
        }

        @Test
        @DisplayName("someone else can't close it (403)")
        void strangerCannotClose() {
            sosInDatabase();

            assertThatThrownBy(() -> caseService.close(42L, stranger, form))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
            assertThat(sos.getStatus()).isEqualTo(CaseStatus.OPEN);
        }

        @Test
        @DisplayName("an SOS someone is helping with can't be closed (409)")
        void cannotCloseWhileHelping() {
            sos.setStatus(CaseStatus.GOING);
            sos.setHelper(helper);
            sosInDatabase();

            assertThatThrownBy(() -> caseService.close(42L, reporter, form))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.CONFLICT))
                    .hasMessageContaining("Mark it safe instead");
        }
    }

    @Nested
    @DisplayName("filters and checks")
    class Checks {

        @Test
        @DisplayName("no status filter = the 3 active statuses")
        void defaultStatusesAreActive() {
            assertThat(CaseService.statusesFor(null))
                    .containsExactly(CaseStatus.OPEN, CaseStatus.GOING, CaseStatus.AT_VET);
        }

        @Test
        @DisplayName("an unknown status or option gives 400")
        void unknownOption() {
            assertThatThrownBy(() -> CaseService.parse(CaseStatus.class, "FLYING"))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.BAD_REQUEST));
        }

        @Test
        @DisplayName("lat without lng, or a radius over 500 km, gives 400")
        void placeChecks() {
            assertThatThrownBy(() -> CaseService.checkPlace(19.1, null, null))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.BAD_REQUEST));
            assertThatThrownBy(() -> CaseService.checkPlace(19.1, 73.2, 501.0))
                    .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.BAD_REQUEST));
        }
    }
}
