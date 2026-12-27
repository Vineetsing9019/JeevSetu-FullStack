package com.jeevsetu.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.jeevsetu.models.OtpCode;

public interface OtpCodeRepository extends JpaRepository<OtpCode, Long> {

    // the newest code for this email and purpose
    Optional<OtpCode> findFirstByEmailAndPurposeOrderByIdDesc(String email, String purpose);

    // Counts one try, but only while fewer than "max" were made. Returns 1 if it was counted, 0 if the limit is reached.
    // It is ONE UPDATE, so many guesses sent at the same moment can't all read "4 tries so far".
    @Transactional
    @Modifying
    @Query("update OtpCode o set o.attempts = o.attempts + 1 where o.id = :id and o.attempts < :max")
    int addTry(@Param("id") Long id, @Param("max") int max);

    // Marks the code used, only if it was not used yet. Returns 0 if someone used it a moment before.
    @Transactional
    @Modifying
    @Query("update OtpCode o set o.used = true where o.id = :id and o.used = false")
    int markUsed(@Param("id") Long id);
}
