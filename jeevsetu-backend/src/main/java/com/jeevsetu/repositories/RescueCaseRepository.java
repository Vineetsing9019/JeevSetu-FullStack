package com.jeevsetu.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jeevsetu.models.Animal;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.RescueCase;

// @EntityGraph = also load the reporter, helper and clinic in the same SQL (no extra query per row)
// Pageable = "only this page": the database returns at most that many rows (LIMIT / OFFSET), never the whole table.
public interface RescueCaseRepository extends JpaRepository<RescueCase, Long> {

    // Distance in km from the place (:lat, :lng) to the SOS, worked out by the database itself
    // (the same great-circle formula as GeoUtil.distanceKm). 6371 = the Earth's radius in km.
    // least(1.0, ...) keeps the number inside acos's range when the two places are the same.
    String KM = "(6371 * acos(least(1.0, cos(radians(:lat)) * cos(radians(c.latitude)) * cos(radians(c.longitude) - radians(:lng))"
            + " + sin(radians(:lat)) * sin(radians(c.latitude)))))";

    // The public list WITH a place: EMERGENCY first, then the nearest. Everything is done in SQL:
    //  - only SOS inside the box (uses the index) and then inside the circle of radiusKm
    //  - not the viewer's own SOS (viewerId = -1 for a guest or the admin: nobody has that id)
    //  - sorted, and cut to one page
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    @Query("select c from RescueCase c where c.removed = false and c.status in :statuses and c.animal in :animals"
            + " and c.reporter.id <> :viewerId"
            + " and c.latitude between :minLat and :maxLat and c.longitude between :minLng and :maxLng"
            + " and " + KM + " <= :radiusKm"
            + " order by case when c.urgency = com.jeevsetu.models.Urgency.EMERGENCY then 0 else 1 end, " + KM + ", c.id")
    List<RescueCase> findNear(@Param("statuses") List<CaseStatus> statuses, @Param("animals") List<Animal> animals,
            @Param("viewerId") Long viewerId, @Param("lat") double lat, @Param("lng") double lng,
            @Param("minLat") double minLat, @Param("maxLat") double maxLat,
            @Param("minLng") double minLng, @Param("maxLng") double maxLng,
            @Param("radiusKm") double radiusKm, Pageable page);

    // The public list WITHOUT a place: the newest first
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    @Query("select c from RescueCase c where c.removed = false and c.status in :statuses and c.animal in :animals"
            + " and c.reporter.id <> :viewerId order by c.createdAt desc, c.id desc")
    List<RescueCase> findNewest(@Param("statuses") List<CaseStatus> statuses, @Param("animals") List<Animal> animals,
            @Param("viewerId") Long viewerId, Pageable page);

    // The numbers on the Nearby tabs: rows of [status, how many], counted by the database (GROUP BY).
    // The same rules as findNear, so the numbers always match the list.
    @Query("select c.status, count(c) from RescueCase c where c.removed = false and c.reporter.id <> :viewerId"
            + " and c.latitude between :minLat and :maxLat and c.longitude between :minLng and :maxLng"
            + " and " + KM + " <= :radiusKm group by c.status")
    List<Object[]> countNearByStatus(@Param("viewerId") Long viewerId, @Param("lat") double lat, @Param("lng") double lng,
            @Param("minLat") double minLat, @Param("maxLat") double maxLat,
            @Param("minLng") double minLng, @Param("maxLng") double maxLng, @Param("radiusKm") double radiusKm);

    // the same without a place ("Any distance", and the public numbers with viewerId = -1)
    @Query("select c.status, count(c) from RescueCase c where c.removed = false and c.reporter.id <> :viewerId group by c.status")
    List<Object[]> countByStatus(@Param("viewerId") Long viewerId);

    // the same, but only inside a "box" around a place (min/max latitude and longitude).
    // MySQL can use the index for this, so only nearby rows are read. The exact km is checked in Java.
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByRemovedFalseAndStatusInAndLatitudeBetweenAndLongitudeBetween(
            List<CaseStatus> statuses, double minLat, double maxLat, double minLng, double maxLng);

    long countByRemovedTrue();

    // flagged = not removed, reported as fake at least once, and not checked by the admin yet
    long countByRemovedFalseAndFlagCountGreaterThanAndReviewedFalse(int flags);

    // how many SOS each of these people reported / helped: one SQL with GROUP BY for the users on the page
    @Query("select c.reporter.id, count(c) from RescueCase c where c.reporter.id in :userIds group by c.reporter.id")
    List<Object[]> countReportsPerUser(@Param("userIds") List<Long> userIds);

    @Query("select c.helper.id, count(c) from RescueCase c where c.helper.id in :userIds group by c.helper.id")
    List<Object[]> countHelpsPerUser(@Param("userIds") List<Long> userIds);

    // rows of [id, status] for these SOS (the bell shows the status of the SOS each notification opens)
    @Query("select c.id, c.status from RescueCase c where c.id in :ids")
    List<Object[]> findStatusByIds(@Param("ids") List<Long> ids);

    // admin "All SOS": hidden ones too, filtered and sorted by the database, one page at a time.
    // removedValues = [true], [false] or both.
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    @Query("select c from RescueCase c where c.status in :statuses and c.removed in :removedValues"
            + " order by c.createdAt desc, c.id desc")
    List<RescueCase> findForAdmin(@Param("statuses") List<CaseStatus> statuses,
            @Param("removedValues") List<Boolean> removedValues, Pageable page);

    // admin "Reported as fake": not removed, at least one flag, not checked yet (the page's Sort = most flags first)
    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByRemovedFalseAndReviewedFalseAndFlagCountGreaterThan(int flags, Pageable page);

    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    Optional<RescueCase> findWithPeopleById(Long id);

    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByReporterIdOrderByUpdatedAtDesc(Long reporterId, Pageable page);

    @EntityGraph(attributePaths = { "reporter", "helper", "clinic" })
    List<RescueCase> findByHelperIdAndRemovedFalseOrderByUpdatedAtDesc(Long helperId, Pageable page);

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
