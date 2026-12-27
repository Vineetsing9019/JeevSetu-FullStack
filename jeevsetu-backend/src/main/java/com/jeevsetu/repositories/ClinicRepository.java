package com.jeevsetu.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jeevsetu.models.Clinic;

public interface ClinicRepository extends JpaRepository<Clinic, Long> {

    boolean existsByNameIgnoreCaseAndPhone(String name, String phone);

    // (the list of all clinics is kept in memory by DirectoryCache: findAll() is asked once, not per request)
}
