package com.jeevsetu.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.jeevsetu.models.CaseUpdate;

public interface CaseUpdateRepository extends JpaRepository<CaseUpdate, Long> {

    // the timeline of one SOS, oldest first, with the person who wrote each line
    @EntityGraph(attributePaths = { "user" })
    List<CaseUpdate> findByRescueCaseIdOrderByCreatedAtAscIdAsc(Long caseId);

    // the timeline line that has this photo (with its SOS and the SOS reporter)
    @EntityGraph(attributePaths = { "rescueCase", "rescueCase.reporter" })
    Optional<CaseUpdate> findFirstByPhotoId(Long photoId);

    // the photo was deleted (demo photo limit): the timeline line stays, without the photo
    @Modifying
    @Query("update CaseUpdate u set u.photoId = null where u.photoId in :ids")
    int clearPhotos(List<Long> ids);
}
