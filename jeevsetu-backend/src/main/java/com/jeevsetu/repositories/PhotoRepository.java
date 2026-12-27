package com.jeevsetu.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jeevsetu.models.Photo;

public interface PhotoRepository extends JpaRepository<Photo, Long> {

    // What one photo request needs, read with ONE query. "bytes" is the full photo or the small copy.
    // (A "projection": Spring fills this interface from the columns named in the query.)
    interface PhotoView {
        String getContentType();
        boolean getHidden();
        Long getOwnerId();
        byte[] getBytes();          // null in findInfo, and in findThumb when the photo has no small copy
    }

    @Query("select p.contentType as contentType, p.hidden as hidden, p.ownerId as ownerId, p.data as bytes from Photo p where p.id = :id")
    Optional<PhotoView> findFull(@Param("id") Long id);

    // the small copy is always a JPEG
    @Query("select 'image/jpeg' as contentType, p.hidden as hidden, p.ownerId as ownerId, p.thumb as bytes from Photo p where p.id = :id")
    Optional<PhotoView> findThumb(@Param("id") Long id);

    // who may see it, without loading any picture bytes (for "do you still have my saved copy?" requests)
    @Query("select p.contentType as contentType, p.hidden as hidden, p.ownerId as ownerId, null as bytes from Photo p where p.id = :id")
    Optional<PhotoView> findInfo(@Param("id") Long id);

    // ids of the photos people uploaded (not the sample photos), oldest first. Only ids: no photo bytes are loaded.
    @Query("select p.id from Photo p where p.demo = false order by p.id")
    List<Long> findUploadedIdsOldestFirst();

    // the admin removed / restored an SOS: its uploaded photos are hidden / shown again.
    // Sample photos are stock pictures shared by several sample SOS, so they are never hidden.
    @Modifying
    @Query("update Photo p set p.hidden = :hidden where p.id in :ids and p.demo = false")
    int setHidden(@Param("ids") List<Long> ids, @Param("hidden") boolean hidden);
}
