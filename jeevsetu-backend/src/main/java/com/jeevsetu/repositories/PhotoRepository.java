package com.jeevsetu.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jeevsetu.models.Photo;

public interface PhotoRepository extends JpaRepository<Photo, Long> {
}
