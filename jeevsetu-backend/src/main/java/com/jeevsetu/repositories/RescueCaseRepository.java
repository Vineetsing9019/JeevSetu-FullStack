package com.jeevsetu.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.RescueCase;

// @EntityGraph = also load the reporter, helper and clinic in the same SQL (no extra query per row)
public interface RescueCaseRepository extends JpaRepository<RescueCase, Long> {

    // SOS that are not hidden by the admin, with one of these statuses (no place filter)
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByRemovedFalseAndStatusIn(List<CaseStatus> statuses);

    // the same, but only inside a "box" around a place (min/max latitude and longitude).
    // MySQL can use the index for this, so only nearby rows are read. The exact km is checked in Java.
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByRemovedFalseAndStatusInAndLatitudeBetweenAndLongitudeBetween(
            List<CaseStatus> statuses, double minLat, double maxLat, double minLng, double maxLng);

    // counts for the public and admin numbers (SQL COUNT, no rows are loaded)
    long countByRemovedFalseAndStatus(CaseStatus status);

    long countByRemovedFalseAndStatusIn(List<CaseStatus> statuses);

    long countByRemovedFalse();

    long countByRemovedTrue();

    // flagged = not removed, reported as fake at least once, and not checked by the admin yet
    long countByRemovedFalseAndFlagCountGreaterThanAndReviewedFalse(int flags);

    // the SOS that has this photo (to hide photos of removed SOS)
    @EntityGraph(attributePaths = { "reporter" })
    Optional<RescueCase> findFirstByPhotoId(Long photoId);

    // how many SOS each person reported / helped: one SQL with GROUP BY instead of 2 queries per user
    @Query("select c.reporter.id, count(c) from RescueCase c group by c.reporter.id")
    List<Object[]> countReportsPerUser();

    @Query("select c.helper.id, count(c) from RescueCase c where c.helper is not null group by c.helper.id")
    List<Object[]> countHelpsPerUser();

    // every SOS, hidden ones too (admin)
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    @Query("select c from RescueCase c")
    List<RescueCase> findAllWithPeople();

    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    Optional<RescueCase> findWithPeopleById(Long id);

    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByReporterIdOrderByUpdatedAtDesc(Long reporterId);

    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByHelperIdAndRemovedFalseOrderByUpdatedAtDesc(Long helperId);

    List<RescueCase> findByClinicId(Long clinicId);

    long countByReporterIdAndStatusAndRemovedFalse(Long reporterId, CaseStatus status);

    // the photo was deleted (demo photo limit): the SOS stays, without the photo
    @Modifying
    @Query("update RescueCase c set c.photoId = null where c.photoId in :ids")
    int clearPhotos(List<Long> ids);

    // CaseTimeoutJob: SOS whose helper went quiet (releaseAt has passed). Sample SOS are skipped.
    // Rows saved before releaseAt existed have none, so for them the old rule is used: going for over an hour.
    @EntityGraph(attributePaths = { "reporter", "helper" })
    @Query("select c from RescueCase c where c.removed = false and c.demo = false "
            + "and c.status = com.jeevsetu.models.CaseStatus.GOING "
            + "and (c.releaseAt < :now or (c.releaseAt is null and c.goingAt < :hourAgo))")
    List<RescueCase> findHelpersToRelease(@Param("now") LocalDateTime now, @Param("hourAgo") LocalDateTime hourAgo);

    // how many SOS this person is on the way to right now (said "I'm going", not reached yet)
    long countByHelperIdAndStatusAndReachedFalseAndRemovedFalse(Long helperId, CaseStatus status);

    // every SOS this person is on the way to or at (used when the admin blocks them)
    @EntityGraph(attributePaths = { "reporter", "helper" })
    List<RescueCase> findByHelperIdAndStatusAndRemovedFalse(Long helperId, CaseStatus status);

    // These three change one column with a plain UPDATE. They do NOT add 1 to the @Version number,
    // so a flag or a timeline update never makes a helper's "I'm going" fail with 409.
    @Modifying
    @Query("update RescueCase c set c.flagCount = c.flagCount + 1 where c.id = :id")
    int addFlag(@Param("id") Long id);

    @Modifying
    @Query("update RescueCase c set c.updatedAt = :now where c.id = :id")
    int touch(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying
    @Query("update RescueCase c set c.releaseAt = :releaseAt where c.id = :id")
    int moveRelease(@Param("id") Long id, @Param("releaseAt") LocalDateTime releaseAt);

    // CaseTimeoutJob: SOS with no change since this time (sample SOS skipped)
    @EntityGraph(attributePaths = { "reporter" })
    List<RescueCase> findByRemovedFalseAndDemoFalseAndStatusAndUpdatedAtBefore(CaseStatus status, LocalDateTime time);

}
