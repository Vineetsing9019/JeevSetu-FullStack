package com.jeevsetu.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.jeevsetu.models.Photo;

public interface PhotoRepository extends JpaRepository<Photo, Long> {

    // ids of the photos people uploaded (not the sample photos), oldest first. Only ids: no photo bytes are loaded.
    @Query("select p.id from Photo p where p.demo = false order by p.id")
    List<Long> findUploadedIdsOldestFirst();
}
