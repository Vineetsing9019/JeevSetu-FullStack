package com.jeevsetu.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jeevsetu.models.CaseFlag;

public interface CaseFlagRepository extends JpaRepository<CaseFlag, Long> {

    boolean existsByRescueCaseIdAndUserId(Long caseId, Long userId);

    @EntityGraph(attributePaths = { "user" })
    List<CaseFlag> findByRescueCaseIdOrderByIdAsc(Long caseId);

    // ids of every SOS this person reported as fake (to fill "flaggedByMe")
    @Query("select f.rescueCase.id from CaseFlag f where f.user.id = :userId")
    List<Long> findCaseIdsFlaggedBy(@Param("userId") Long userId);
}
