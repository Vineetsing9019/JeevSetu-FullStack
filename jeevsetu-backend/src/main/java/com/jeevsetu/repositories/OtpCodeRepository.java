package com.jeevsetu.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jeevsetu.models.OtpCode;

public interface OtpCodeRepository extends JpaRepository<OtpCode, Long> {

    // the newest code for this email and purpose
    Optional<OtpCode> findFirstByEmailAndPurposeOrderByIdDesc(String email, String purpose);
}
