package com.jeevsetu.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jeevsetu.models.Clinic;

public interface ClinicRepository extends JpaRepository<Clinic, Long> {

    boolean existsByNameIgnoreCaseAndPhone(String name, String phone);

    // clinics inside a box around a place (the nearest ones are then sorted in Java)
    List<Clinic> findByLatitudeBetweenAndLongitudeBetween(double minLat, double maxLat, double minLng, double maxLng);
}
